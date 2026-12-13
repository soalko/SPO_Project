'use strict';
const $ = selector => document.querySelector(selector);
const main = $('#main'), modal = $('dialog');
const roles = {CASHIER:'Кассир', PASSENGER:'Пассажир', ADMIN:'Администратор'};
const statuses = {CREATED:'Создана', CONFIRMED:'Подтверждена', PAID:'Оплачена', COMPLETED:'Завершена', CANCELLED:'Отменена'};
const next = {CREATED:'CONFIRMED', CONFIRMED:'PAID', PAID:'COMPLETED'};
const verbs = {CONFIRMED:'Подтвердить', PAID:'Отметить оплату', COMPLETED:'Завершить поездку', CANCELLED:'Отменить бронь'};
const esc = value => String(value ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const date = value => value.slice(0,10).split('-').reverse().join('.');
const money = value => value.toLocaleString('ru-RU') + ' ₽';
const when = value => date(value) + ' · ' + value.slice(11,16);
const values = form => Object.fromEntries(new FormData(form));
const options = choices => Object.entries(choices).map(([v,t]) => `<option value="${esc(v)}">${esc(t)}</option>`).join('');
const button = (text,action,id='',style='') => `<button type="button" class="${style}" data-action="${action}" data-id="${esc(id)}">${esc(text)}</button>`;
const field = (label,name,type='text',extra='') => `<label>${label}<input required type="${type}" name="${name}" ${extra}></label>`;
const submit = text => `<button class="primary" type="submit">${text}</button>`;
const errorBox = '<p class="error" role="alert"></p>';
const staff = () => session.user.role !== 'PASSENGER';
let session, refresh, section, params, rows, revision = 0, timer;

function notice(text) {
  $('#notice').textContent = text;
  clearTimeout(timer);
  timer = setTimeout(() => $('#notice').textContent = '', 4000);
}

async function request(path, method='GET', data, token) {
  const headers = {Accept:'application/json'};
  if (token) headers.Authorization = 'Bearer ' + token;
  if (data) headers['Content-Type'] = 'application/json';
  const res = await fetch('/api/v1/' + path, {method, headers, body:JSON.stringify(data), cache:'no-store'})
    .catch(() => { throw Error('Нет связи с сервером. Проверьте соединение и обновите список.'); });
  const result = await res.text();
  let payload;
  if (result) {
    try { payload = JSON.parse(result); } catch { throw Error('Сервер недоступен. Повторите запрос позже.'); }
  }
  if (!res.ok) {
    const details = payload?.errors || [];
    const text = details.map(e => e.label + ' — ' + e.message).join('\n');
    throw Object.assign(Error(text || payload?.message || 'Ошибка запроса'), {status:res.status, details});
  }
  return payload;
}

async function api(path, method, data) {
  const current = session;
  try {
    const response = await request(path,method,data,current.accessToken);
    if (!session || session.user.id !== current.user.id) throw Error('Сеанс завершён');
    return response;
  } catch (e) {
    if (e.status !== 401 || !session) throw e;
    if (session === current) {
      // Одноразовый refresh-токен используется один раз даже при параллельных запросах.
      refresh ??= request('auth/refresh','POST',{refreshToken:current.refreshToken})
        .then(pair => { if (session === current) session = pair; })
        .catch(err => {
          if (err.status === 401 && session === current) signOut();
          throw err;
        }).finally(() => refresh = null);
      await refresh;
    }
    if (!session || session.user.id !== current.user.id) throw Error('Войдите заново');
    if (path === 'auth/logout') data.refreshToken = session.refreshToken;
    return request(path,method,data,session.accessToken);
  }
}

function bind(form, handler) {
  form.onsubmit = async event => {
    event.preventDefault();
    const send = form.querySelector('[type=submit]');
    if (send.disabled) return;
    send.disabled = true;
    const box = form.querySelector('.error');
    box.textContent = '';
    form.querySelectorAll('[aria-invalid]').forEach(x => x.removeAttribute('aria-invalid'));
    try {
      await handler(values(form));
    } catch (e) {
      box.textContent = e.message;
      for (const detail of e.details || []) form.elements.namedItem(detail.field)?.setAttribute('aria-invalid','true');
      box.scrollIntoView({block:'nearest'});
      form.querySelector('[aria-invalid]')?.focus();
    } finally { send.disabled = false; }
  };
}

function dialog(title, body, send, handler) {
  modal.innerHTML = `<div class="between"><h2 id="modal-title">${esc(title)}</h2>${button('Закрыть','close','','link')}</div>
    <form>${body}${errorBox}${send ? '<div class="end">'+submit(send)+'</div>' : ''}</form>`;
  modal.showModal();
  modal.scrollTop = 0;
  if (handler) bind($('dialog form'), handler);
}

function signOut() {
  revision++;
  session = null;
  rows = [];
  modal.close();
  modal.replaceChildren();
  $('nav').replaceChildren();
  $('#account').replaceChildren();
  auth(false);
}

const emailField = field('Электронная почта','email','email','autocomplete="username" maxlength="100"');
const passwordField = field('Пароль','password','password','minlength="8" maxlength="72" autocomplete="new-password" placeholder="От 8 символов, буквы и цифры"');
const personFields = field('Фамилия, имя и отчество','fullName','text','maxlength="150"') +
  `<div class="grid">${field('Паспорт','passportNumber','text','placeholder="4510 123456" maxlength="11"')}
    ${field('Дата рождения','birthDate','date')}</div>` + field('Телефон','phone','tel','placeholder="+79001234567"') + emailField;

function auth(register) {
  main.innerHTML = `<div class="welcome"><div><p class="kicker">Железнодорожные билеты</p>
    <h1>Планируйте<br>поездки</h1><p>Выберите место, оформите бронь и следите за её статусом.</p>
    <svg viewBox="0 0 480 136" aria-hidden="true">
     <path d="M-5 112H480M25 121H420" stroke="#226157" stroke-width="3"/>
     <path d="M0 16H240Q304 16 363 60L413 96Q425 108 399 108H0" fill="#115149"/>
     <path d="M0 27H234Q292 27 341 61H0" fill="#d9efe6"/>
     <path d="M0 81H390L401 89H0" fill="#caef77"/>
     <path d="M12 24V64M68 24V64M124 24V64M180 24V64M233 24V64" stroke="#115149" stroke-width="10"/>
    </svg></div>
    <form class="panel"><h2>${register?'Регистрация пассажира':'Вход в систему'}</h2>
    ${register ? personFields + passwordField : emailField + field('Пароль','password','password','autocomplete="current-password"')}
    ${errorBox}${submit(register?'Создать аккаунт':'Войти')}
    ${button(register?'У меня есть аккаунт':'Зарегистрироваться как пассажир',register?'login':'register','','link')}</form></div>`;
  bind($('main form'), async data => {
    session = await request('auth/' + (register ? 'register' : 'login'),'POST',data);
    const tabs = {bookings:staff()?'Бронирования':'Мои поездки'};
    if (staff()) Object.assign(tabs,{passengers:'Пассажиры', statistics:'Статистика'});
    if (session.user.role === 'ADMIN') Object.assign(tabs,{users:'Сотрудники и доступ','audit-log':'Журнал',feedback:'Отзывы'});
    $('nav').innerHTML = Object.entries(tabs).map(([key,name]) => button(name,'tab',key)).join('');
    $('#account').innerHTML = button(roles[session.user.role],'account') + button('Выйти','logout');
    await show('bookings');
  });
}

function filters() {
  if (section === 'bookings') return `<input aria-label="Поезд" name="trainNumber" placeholder="№ поезда">
    <input aria-label="Станция отправления" name="routeFrom" placeholder="Откуда">
    <input aria-label="Станция прибытия" name="routeTo" placeholder="Куда">
    <select aria-label="Статус" name="status"><option value="">Все статусы</option>${options(statuses)}</select>
    <select aria-label="Порядок" name="sort">${options({'id,desc':'Сначала новые',departureDate:'По отправлению',price:'По цене'})}</select>`;
  if (section === 'passengers') return '<input name="search" aria-label="Поиск пассажира" placeholder="ФИО, паспорт или почта">';
  if (section === 'audit-log') return '<select aria-label="Объект" name="entityType"><option value="">Все действия</option><option value="BOOKING">Брони</option><option value="PASSENGER">Пассажиры</option><option value="USER">Аккаунты</option></select>';
  return '';
}

function bookingRow(b) {
  return `<article class="ticket">
    <div><small>№ ${b.id} · Поезд ${esc(b.trainNumber)}</small><h3>${esc(b.routeFrom)} → ${esc(b.routeTo)}</h3>
    ${esc(b.passengerFullName)}</div>
    <div><small>Отправление</small><strong>${date(b.departureDate)} · ${b.departureTime.slice(0,5)}</strong>
    Вагон ${b.wagonNumber}, место ${b.seatNumber}</div>
    <div><span class="badge ${b.status}">${esc(b.statusName)}</span><strong>${money(b.price)}</strong></div>
    <div>${button('Открыть','details',b.id)}</div></article>`;
}

function row(item) {
  const id = item.id;
  switch (section) {
    case 'bookings': return bookingRow(item);
    case 'passengers': return `<article><div><h3>${esc(item.fullName)}</h3>${esc(item.email)} · ${esc(item.phone)}</div>
      <div class="actions">${button('Изменить','person',id)}${button('Брони','history',id)}${button('Оформить','new',id,'primary')}</div></article>`;
    case 'users': return `<article><div>${esc(item.email)}<small>${roles[item.role]} · ${item.enabled?'Активен':'Заблокирован'}</small></div>
      ${id === session.user.id?'Ваш аккаунт':button(item.enabled?'Заблокировать':'Разблокировать','toggle',id)}</article>`;
    case 'feedback': return `<article><div><small>${when(item.createdAt)} · Оценка ${item.rating} из 5</small>${esc(item.message)}</div></article>`;
    case 'audit-log': return `<article><div><small>${when(item.createdAt)} · ${esc(item.userEmail)}</small>
      ${esc(item.action)} · ${esc(item.entityType)} № ${item.entityId}　${esc(item.details)}</div></article>`;
  }
}

async function show(tab, query={}) {
  const rev = ++revision;
  section = tab;
  params = {...(tab === 'bookings'?{sort:'id,desc'}:{}), ...query};
  modal.close();
  const active = $('nav [data-id="'+tab+'"]');
  document.querySelectorAll('nav button').forEach(x => x.classList.toggle('active', x === active));
  const add = {bookings:button('＋ Новая бронь',staff()?'select':'new','','primary'),
    passengers:button('＋ Новый пассажир','person','','primary'), users:button('＋ Добавить кассира','cashier','','primary')};
  main.innerHTML = `<div class="between"><h1>${active.textContent}</h1><div class="actions">${button('Обновить','reload') + (add[tab] || '')}</div></div>
    ${filters()?`<form class="filters">${filters()}${submit('Найти')}${button('Сбросить','tab',tab,'link')}${errorBox}</form>`:''}
    <div id="results" aria-live="polite">Загрузка…</div>`;
  const form = $('.filters');
  if (form) {
    for (const [k,v] of Object.entries(params)) if (form.elements.namedItem(k)) form.elements.namedItem(k).value = v;
    bind(form, data => show(tab,{...data, passengerId:params.passengerId || ''}));
  }
  try {
    const queryString = new URLSearchParams(Object.entries(params).filter(([,v]) => v !== ''));
    const data = await api(tab + '?' + queryString);
    if (rev !== revision) return;
    if (tab === 'statistics') return statistics(data);
    rows = data.items;
    const pages = data.totalPages > 1 ? `<div class="actions">${data.page ? button('Назад','page',data.page-1):''}
      ${data.page+1} / ${data.totalPages}${data.page+1<data.totalPages ? button('Далее','page',data.page+1):''}</div>` : '';
    $('#results').innerHTML = `<div class="between"><small>Записей · ${data.totalItems}${params.passengerId?'　Пассажир № '+Number(params.passengerId):''}</small>${pages}</div>` +
      (rows.map(row).join('') || '<div class="empty">Записей нет. Измените условия поиска или обновите список.</div>');
  } catch(e) { if (rev === revision) $('#results').textContent = e.message; }
}

function statistics(data) {
  const items = {'Пассажиры':data.totalPassengers,'Всего броней':data.totalBookings,'Активные':data.activeBookings,
    'Завершённые':data.completedBookings,'Отменённые':data.cancelledBookings,'Средняя цена':money(data.averagePrice)};
  $('#results').innerHTML = `<div class="metrics">${Object.entries(items).map(([k,v]) =>
    `<div class="panel"><small>${k}</small><h2>${v}</h2></div>`).join('')}</div>
    <h2>Брони по поездам</h2><p>Включены все статусы, в том числе отменённые брони.</p>` +
    Object.entries(data.bookingsByTrain).map(([n,count]) => `<article><b>${esc(n)}</b>
    <meter min="0" max="${data.totalBookings}" value="${count}"></meter>${count}</article>`).join('');
}

function passengerForm(item) {
  dialog(item?'Данные пассажира':'Новый пассажир',personFields,'Сохранить',async data => {
    const saved = await api(item?'passengers/'+item.id:'passengers',item?'PUT':'POST',data);
    if (!staff()) { modal.close(); notice('Профиль обновлён. Логин остаётся прежним.'); return; }
    await show('passengers',{search:saved.email});
    notice('Данные сохранены');
  });
  if (item) fill(item);
}

function fill(data) {
  for (const [k,v] of Object.entries(data)) {
    const input = $('dialog form').elements.namedItem(k);
    if (input) input.value = v;
  }
}

function choosePassenger() {
  dialog('Выберите пассажира',`<label>ФИО, паспорт или почта<input type="search" name="search"></label>
    <div id="matches"></div>${button('＋ Новый пассажир','person','','link')}`,'Найти',async data => {
    const result = await api('passengers?size=6&search=' + encodeURIComponent(data.search));
    if (!$('#matches')) return;
    $('#matches').innerHTML = result.items.map(p => button(p.fullName + ' · ' + p.email,'new',p.id)).join('') ||
      'Совпадений нет. Уточните запрос или добавьте пассажира.';
    if (result.totalPages > 1) $('#matches').append('Показаны первые 6 записей. Уточните запрос.');
  });
  $('dialog form').requestSubmit();
}

function bookingForm(person, booking) {
  const title = booking ? 'Изменение брони № ' + booking.id : 'Новая бронь';
  dialog(title,`<div class="summary">${esc(person.fullName)} · ${esc(person.email)}</div>
    <div class="grid">${field('Откуда','routeFrom','text','placeholder="Москва" maxlength="100"')}
    ${field('Куда','routeTo','text','placeholder="Санкт-Петербург" maxlength="100"')}</div>
    <div class="grid three">${field('Поезд','trainNumber','text','placeholder="016А" maxlength="4"')}
    ${field('Дата отправления','departureDate','date') }${field('Время','departureTime','time')}</div>
    <div class="grid three">${field('Вагон','wagonNumber','number','min="1" max="20" value="1"')}
    ${field('Место','seatNumber','number','min="1" max="50" placeholder="1–50"')}
    ${field('Цена, ₽','price','number','min="1000" max="100000" step="0.01" placeholder="3500"')}</div>
    <div class="between"><b>Места в вагоне</b>${button('Обновить места','seats','','link')}</div>
    <div id="seats" aria-live="polite"></div>`,booking?'Сохранить':'Оформить бронь',async data => {
    data.passengerId = person.id;
    for (const key of ['price','wagonNumber','seatNumber']) data[key] = Number(data[key]);
    const result = await api(booking?'bookings/'+booking.id:'bookings',booking?'PUT':'POST',data);
    await show('bookings');
    notice('Бронь № ' + result.id + (booking?' обновлена':' оформлена'));
  });
  if (booking) fill(booking);
  const fields = $('dialog form').elements;
  fields.trainNumber.oninput = () => {
    fields.trainNumber.value = fields.trainNumber.value.toUpperCase();
    seats();
  };
  fields.wagonNumber.oninput = fields.departureDate.onchange = seats;
  fields.seatNumber.oninput = markSeat;
  seats();
}

function markSeat() {
  const selected = Number($('[name=seatNumber]').value);
  document.querySelectorAll('#seats button').forEach(el => el.setAttribute('aria-pressed', Number(el.dataset.id) === selected));
}

let seatRequest = 0;
async function seats() {
  const key = ++seatRequest;
  const box = $('#seats');
  const {trainNumber, wagonNumber, departureDate} = values($('dialog form'));
  box.textContent = 'Чтобы увидеть свободные места, укажите поезд, дату и вагон.';
  if (trainNumber.length !== 4 || !departureDate || !wagonNumber) return;
  box.textContent = 'Проверяем занятость…';
  try {
    const taken = await api('bookings/occupied-seats?' + new URLSearchParams({trainNumber,wagonNumber,departureDate}));
    if (key !== seatRequest) return;
    box.innerHTML = `<div class="map">${Array.from({length:50},(_,i) => taken.includes(i+1) ?
      `<button type="button" disabled aria-label="Место ${i+1} занято">${i+1}</button>` : button(i+1,'seat',i+1)).join('')}</div>
      <small>Свободно · ${50-taken.length} из 50　 Зачёркнутые места заняты</small>`;
    markSeat();
  } catch (e) { box.textContent = e.message; }
}

function details(b) {
  const change = next[b.status];
  dialog('Бронь № ' + b.id, `<div class="summary"><span class="badge ${b.status}">${esc(b.statusName)}</span>
    <h2>${esc(b.routeFrom)} → ${esc(b.routeTo)}</h2>
    <p>${date(b.departureDate)} · ${b.departureTime.slice(0,5)} · Поезд ${esc(b.trainNumber)}</p>
    <p>${esc(b.passengerFullName)}</p>Вагон ${b.wagonNumber} · Место ${b.seatNumber} · ${money(b.price)}</div>
    <div class="actions">${button('Печать','print')}
    ${staff() && change && b.status !== 'PAID' ? button('Изменить','edit',b.id) : ''}
    ${change ? button('Отменить бронь','CANCELLED',b.id,'danger') : ''}
    ${change && staff()?button(verbs[change],change,b.id,'primary'):''}</div>`);
}

function confirmStatus(b, status) {
  dialog(verbs[status] + '?', `<p>Бронь № ${b.id} · ${esc(b.passengerFullName)} · ${money(b.price)}</p>
    <p>${esc(b.routeFrom)} → ${esc(b.routeTo)}, ${date(b.departureDate)}, место ${b.seatNumber}</p>
    ${status === 'CANCELLED'?'<p>Место снова станет доступно. Восстановить бронь нельзя.</p>':''}
    ${status === 'PAID'?'<p>Подтвердите получение денег в кассе.</p>':''}`,verbs[status], async () => {
    await api('bookings/'+b.id+'/status','PATCH',{status});
    await show(section,params);
    notice('Бронь № ' + b.id + ' · ' + statuses[status]);
  });
}

function account() {
  const user = session.user;
  dialog(roles[user.role],`<p>${esc(user.email)}</p><div class="actions">
    ${!staff() && user.passengerId?button('Мой профиль','profile'):''}
    ${button('Сменить пароль','password')}${button('Оставить отзыв','review','','primary')}</div>`);
}

async function action(el) {
  const {action:a,id} = el.dataset;
  const item = rows?.find(r => r.id === Number(id));
  if (verbs[a]) return confirmStatus(item,a);
  switch(a) {
    case 'login': case 'register': return auth(a === 'register');
    case 'tab': return show(id);
    case 'reload': return show(section,params);
    case 'page': return show(section,{...params,page:id});
    case 'close': return modal.close();
    case 'account': return account();
    case 'logout':
      try { await api('auth/logout','POST',{refreshToken:session.refreshToken}); }
      finally { signOut(); }
      return;
    case 'password':
      return dialog('Сменить пароль',field('Текущий пароль','currentPassword','password','autocomplete="current-password"') +
        field('Новый пароль','newPassword','password','autocomplete="new-password" minlength="8" maxlength="72" placeholder="От 8 символов, буквы и цифры"'),
        'Сохранить',async data => {
          await api('auth/change-password','POST',data);
          signOut();
          notice('Пароль изменён. Войдите заново.');
        });
    case 'review':
      return dialog('Оставить отзыв',`<label>Оценка<select name="rating">${[5,4,3,2,1].map(n => `<option>${n}</option>`).join('')}</select></label>
        <label>Что удобно и что можно улучшить?<textarea name="message" rows="4" maxlength="500" required></textarea></label>
        <small>Не указывайте личные данные. Отзыв увидит администратор.</small>`,'Отправить',async data => {
        await api('feedback','POST',{...data,rating:Number(data.rating)});
        modal.close();
        notice('Спасибо за отзыв!');
      });
    case 'profile': return passengerForm(await api('passengers/'+session.user.passengerId));
    case 'person': return passengerForm(item);
    case 'history': return show('bookings',{passengerId:id});
    case 'select': return choosePassenger();
    case 'new': case 'edit': {
      const pid = a === 'edit' ? item.passengerId : (id || session.user.passengerId);
      if (!pid) throw Error('Профиль не найден. Обратитесь к администратору.');
      const current = revision;
      const person = await api('passengers/'+pid);
      if (current === revision) bookingForm(person,a === 'edit' ? item : null);
      return;
    }
    case 'seats': return seats();
    case 'seat': $('[name=seatNumber]').value = id; return markSeat();
    case 'details': {
      const current = revision;
      const data = await api('bookings/'+id);
      if (current === revision) {
        rows = rows.map(b => b.id === data.id ? data : b);
        details(data);
      }
      return;
    }
    case 'print': return window.print();
    case 'cashier':
      return dialog('Добавить кассира',emailField+passwordField,'Создать',async data => {
        await api('users','POST',{...data,role:'CASHIER'});
        await show('users',{sort:'id,desc'});
      });
    case 'toggle':
      return dialog(el.textContent + ' доступ?',`<p>${esc(item.email)}</p>`,el.textContent,async () => {
        await api('users/'+id,'PATCH',{enabled:!item.enabled});
        await show('users',params);
      });
  }
}

document.addEventListener('click', event => {
  const el = event.target.closest('[data-action]');
  if (el) action(el).catch(e => {
    if (modal.open) $('dialog .error').textContent = e.message;
    else notice(e.message);
  });
});
signOut();
