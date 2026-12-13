"""Испытания отдельного учебного стенда. Создаёт тестового пассажира и бронь."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import date, timedelta
import json
import math
import secrets
import ssl
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8443)
    transport = parser.add_mutually_exclusive_group(required=True)
    transport.add_argument("--local-http", action="store_true", help="Без TLS только на 127.0.0.1")
    transport.add_argument("--ca", help="Доверенный сертификат PEM")
    args = parser.parse_args()
    scheme = "http" if args.local_http else "https"
    base = f"{scheme}://127.0.0.1:{args.port}"
    context = None if args.local_http else ssl.create_default_context(cafile=args.ca)

    def request(path, *, token=None, body=None, method=None, expected=200):
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        data = json.dumps(body).encode() if body is not None else None
        req = Request(base + path, data=data, headers=headers, method=method)
        try:
            response = urlopen(req, context=context, timeout=5)
        except HTTPError as error:
            response = error
        with response:
            if response.status != expected:
                raise RuntimeError(f"{path}: HTTP {response.status}, ожидался {expected}")
            return json.load(response)

    def require(condition, message):
        if not condition:
            raise RuntimeError(message)

    require(request("/actuator/health")["status"] == "UP", "БД/API недоступны")
    bookings = "/api/v1/bookings"
    request(bookings, expected=401)
    number = f"{secrets.randbelow(10**10):010d}"
    passenger = dict(email=f"pr3-{number}@example.test", passportNumber=f"{number[:4]} {number[4:]}",
                     fullName="Орлов Пётр Иванович", birthDate="1995-04-10",
                     phone="+79001112233", password="Q7" + secrets.token_hex(12))
    token = request("/api/v1/auth/register", body=passenger, expected=201)["accessToken"]
    request("/api/v1/users", token=token, expected=403)
    trip = dict(trainNumber="016А", routeFrom="Москва", routeTo="Казань",
                departureDate=str(date.today() + timedelta(days=7)), departureTime="09:15",
                wagonNumber=5, seatNumber=23, price=3500)
    booking = request(bookings, body=trip, token=token, expected=201)
    path = f"{bookings}/{booking['id']}"
    try:
        require(request(path, token=token)["status"] == "CREATED", "Ошибка чтения брони")
        request(bookings, body=trip, token=token, expected=409)
        print("health UP; регистрация 201; бронь 201/200; повтор 409; права 401/403")

        def measure(_):
            start = time.perf_counter()
            try:
                page = request(bookings + "?size=10", token=token)
                ok = any(row["id"] == booking["id"] for row in page["items"])
            except (OSError, URLError, RuntimeError, ValueError, KeyError):
                ok = False
            return (time.perf_counter() - start) * 1000, ok

        all_ok = True
        for clients in (1, 4, 12):
            count = 240
            start = time.perf_counter()
            with ThreadPoolExecutor(max_workers=clients) as pool:
                samples = list(pool.map(measure, range(count)))
            elapsed = time.perf_counter() - start
            times = sorted(ms for ms, ok in samples)
            errors = sum(not ok for _, ok in samples)
            print(f"clients={clients} requests={count} errors={errors} "
                  f"rps={count/elapsed:.1f} p50_ms={times[math.ceil(count * .50)-1]:.1f} "
                  f"p95_ms={times[math.ceil(count * .95)-1]:.1f}")
            all_ok &= errors == 0
        require(all_ok, "Обнаружены ошибки под нагрузкой")
    finally:
        cancelled = request(path + "/status", token=token, method="PATCH",
                            body={"status": "CANCELLED"})
        require(cancelled["status"] == "CANCELLED", "Ошибка отмены")
        print("Отмена брони подтверждена")


if __name__ == "__main__":
    main()
