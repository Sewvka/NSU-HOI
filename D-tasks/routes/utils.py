from fastapi import APIRouter
from database import db
import random

router = APIRouter(prefix="/api/v1/utils", tags=["Utilities"])

@router.get("/random-route")
async def get_random_route():
    # Находим случайный маршрут из всех доступных, так как демо-данные могут быть в прошлом
    row = await db.fetchrow("""
        SELECT r.departure_airport, r.arrival_airport, f.scheduled_departure::date as dep_date
        FROM bookings.flights f
        JOIN bookings.routes r ON f.route_no = r.route_no
        OFFSET floor(random() * (SELECT count(*) FROM bookings.flights)) LIMIT 1
    """)
    if not row:
        return {"origin": "Moscow", "destination": "Kazan", "date": "2025-10-01"}
    
    # Получаем названия городов для кодов
    async def get_city(code):
        r = await db.fetchrow("SELECT city ->> 'en' as city FROM bookings.airports_data WHERE airport_code = $1", code)
        return r['city']

    return {
        "origin": await get_city(row['departure_airport']),
        "destination": await get_city(row['arrival_airport']),
        "date": str(row['dep_date'])
    }

@router.get("/random-passenger")
async def get_random_passenger():
    names = ["IVAN IVANOV", "PETR PETROV", "SOPHIYA SMIRNOVA", "DMITRY VOLKOV", "ELENA KUZNETSOVA"]
    return {
        "name": random.choice(names),
        "id": f"{random.randint(1000, 9999)} {random.randint(100000, 999999)}"
    }

@router.get("/random-ticket")
async def get_random_ticket():
    # Находим случайный билет, у которого есть сегмент без посадочного талона
    row = await db.fetchrow("""
        SELECT s.ticket_no, s.flight_id 
        FROM bookings.segments s
        LEFT JOIN bookings.boarding_passes bp ON s.ticket_no = bp.ticket_no AND s.flight_id = bp.flight_id
        WHERE bp.ticket_no IS NULL
        LIMIT 1 OFFSET floor(random() * 1000);
    """)
    if not row:
        return {"ticket_no": "0005430000000", "flight_id": 1}
    return row
