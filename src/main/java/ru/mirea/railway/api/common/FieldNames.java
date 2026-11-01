package ru.mirea.railway.api.common;

import java.util.Map;

/**
 * Соответствие названий полей из доменных валидаторов (для пользователя)
 * именам полей JSON. Валидаторы общие с десктопным клиентом.
 */
public final class FieldNames {

    private static final Map<String, String> LABEL_TO_FIELD = Map.ofEntries(
            Map.entry("Пассажир", "passengerId"),
            Map.entry("Номер поезда", "trainNumber"),
            Map.entry("Откуда", "routeFrom"),
            Map.entry("Куда", "routeTo"),
            Map.entry("Дата отправления", "departureDate"),
            Map.entry("Время", "departureTime"),
            Map.entry("Вагон", "wagonNumber"),
            Map.entry("Место", "seatNumber"),
            Map.entry("Цена", "price"),
            Map.entry("Статус", "status"),
            Map.entry("ФИО", "fullName"),
            Map.entry("Паспорт", "passportNumber"),
            Map.entry("Email", "email"),
            Map.entry("Телефон", "phone"),
            Map.entry("Дата рождения", "birthDate"),
            Map.entry("Пароль", "password"),
            Map.entry("Роль", "role"));

    private FieldNames() {
    }

    /**
     * Возвращает имя поля JSON по его названию. Неизвестные названия
     * (уже в формате JSON) возвращаются без изменений.
     */
    public static String toJsonField(String label) {
        return LABEL_TO_FIELD.getOrDefault(label, label);
    }
}
