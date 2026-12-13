// Выполнять только на отдельной учебной базе. Тест оставляет записи для показа.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');

async function run(browser) {
  const page = await browser.newPage({viewport:{width:1120,height:940}, locale:'ru-RU', deviceScaleFactor:1.5});
  page.setDefaultTimeout(5000);
  const errors = [];
  page.on('pageerror', e => {console.error(e.message); errors.push(e.message);});
  const click = (name, root = page) => root.getByRole('button',{name,exact:true}).first().click();
  const dialog = page.locator('dialog');
  const fill = async fields => {
    for (const [name,val] of Object.entries(fields)) {
      await page.locator('[name="'+name+'"]:visible').last().fill(String(val));
    }
  };
  const wait = text => page.getByText(text,{exact:true}).filter({visible:true}).first().waitFor();
  const shot = async (name, area) => {
    if (!process.env.SHOTS) return;
    const options = {path:process.env.SHOTS+'/'+name+'.png'};
    if (area) await area.screenshot(options);
    else await page.screenshot(options);
  };
  const login = async (email,password) => {
    await fill({email,password});
    await click('Войти');
    await wait('Пассажиры');
  };
  const id = Date.now().toString().slice(-6);
  const passenger = {fullName:'Орлова Анна Сергеевна',passportNumber:'4510 '+id,
    birthDate:'1999-02-13',phone:'+79000000011',email:'orlova'+id+'@example.org'};
  const trainNumber = id.slice(-3)+'А';
  const date = new Date(Date.now()+11*86400000).toISOString().slice(0,10);
  const trip = {routeFrom:'Москва',routeTo:'Санкт-Петербург',trainNumber,departureDate:date,
    departureTime:'08:15',wagonNumber:'5',price:'3500'};
  const base = process.env.DEMO_URL || 'http://127.0.0.1:18561';
  assert.equal(new URL(base).hostname,'127.0.0.1');
  await page.goto(base);
  await shot('login');
  await login('cashier@demo.local',process.env.CASHIER_PASSWORD);
  await click('Пассажиры');
  await click('＋ Новый пассажир');
  await fill(passenger);
  await click('Сохранить');
  await wait(passenger.fullName);
  await click('Брони');
  await wait('＋ Новая бронь');
  await click('＋ Новая бронь');
  await fill({search:passenger.email});
  await click('Найти',dialog);
  await dialog.locator('#matches button').filter({hasText:passenger.email}).click();
  await wait('Новая бронь');
  await fill(trip);
  await click('23',dialog);
  await click('Оформить бронь');
  await wait('Создана');
  await click('Открыть');
  await click('Подтвердить',dialog);
  await click('Подтвердить',dialog);
  await wait('Подтверждена');
  await click('Открыть');
  await click('Отметить оплату',dialog);
  await click('Отметить оплату',dialog);
  await wait('Оплачена');
  await click('Выйти');
  await click('Зарегистрироваться как пассажир');
  await fill({...passenger,fullName:'Петров Илья Олегович',passportNumber:'4501 '+id,
    email:'petrov'+id+'@example.org',password:'Example24680'});
  await click('Создать аккаунт');
  await wait('Мои поездки');
  await page.locator('main .empty').waitFor();
  await click('＋ Новая бронь');
  await wait('Новая бронь');
  await fill({...trip,seatNumber:'23'});
  await dialog.locator('button[disabled][aria-label="Место 23 занято"]').waitFor();
  await click('Оформить бронь');
  await dialog.locator('.error').filter({hasText:'занято'}).waitFor();
  await click('24',dialog);
  await click('Оформить бронь');
  await wait('Создана');
  await click('Открыть');
  await click('Отменить бронь',dialog);
  await click('Отменить бронь',dialog);
  await wait('Отменена');
  await click('Пассажир');
  await click('Оставить отзыв');
  await fill({message:'Проверка формы отзыва. Тестовый сценарий '+id});
  await click('Отправить');
  await wait('Спасибо за отзыв!');
  await click('Выйти');
  await login('cashier@demo.local',process.env.CASHIER_PASSWORD);
  await click('Пассажиры');
  await fill({search:passenger.email});
  await click('Найти');
  await page.locator('article').filter({hasText:passenger.email}).getByText('Оформить').click();
  await wait('Новая бронь');
  await fill(trip);
  await click('24',dialog);
  await shot('form',dialog);
  await click('Оформить бронь');
  await wait('Создана');
  await fill({trainNumber});
  await click('Найти');
  await page.locator('article').nth(2).waitFor();
  await page.locator('#notice').waitFor({state:'hidden',timeout:6000});
  const firstTicket = await page.locator('article').first().boundingBox();
  assert.ok(firstTicket.y + firstTicket.height < 760);
  await shot('list');
  await page.setViewportSize({width:390,height:844});
  assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
  await page.locator('article').filter({hasText:'Оплачена'}).getByText('Открыть').click();
  await click('Завершить поездку',dialog);
  await click('Завершить поездку',dialog);
  await wait('Завершена');
  await click('Статистика');
  await wait('Брони по поездам');
  await click('Выйти');
  await page.setViewportSize({width:1160,height:780});
  await login('admin@demo.local',process.env.ADMIN_PASSWORD);
  await click('Отзывы');
  await page.getByText('Тестовый сценарий '+id,{exact:false}).waitFor();
  await click('Журнал');
  await page.locator('article').first().waitFor();
  await click('Выйти');
  assert.deepEqual(errors,[]);
  console.log('OK: кассир, пассажир, администратор, занятое место, отмена и повторная продажа, завершение, отзыв, журнал');
}

(async () => {
  const browser = await chromium.launch({channel:'chrome',headless:true});
  try { await run(browser); } finally { await browser.close(); }
})().catch(err => {console.error(err); process.exitCode = 1;});
