from fastapi import APIRouter
from database import db
from models import ScheduleEntry
from typing import List
from datetime import time

router = APIRouter(prefix="/api/v1/airports", tags=["Schedules"])

@router.get("/{airport_code}/schedule/inbound", response_model=List[ScheduleEntry])
async def inbound_schedule(airport_code: str):
    # Берем реальные рейсы из таблицы flights, прилетающие в этот аэропорт
    # Ограничиваем 20-ю рейсами для наглядности
    rows = await db.fetch("""
        SELECT 
            ARRAY[EXTRACT(DOW FROM f.scheduled_departure)::int] as days_of_week, 
            f.scheduled_arrival::time as scheduled_time, 
            f.route_no as flight_no, 
            r.departure_airport as point
        FROM bookings.flights f
        JOIN bookings.routes r ON f.route_no = r.route_no AND f.scheduled_departure <@ r.validity
        WHERE r.arrival_airport = $1
        ORDER BY f.scheduled_arrival
        LIMIT 20
    """, airport_code.upper())
    return [ScheduleEntry(**row) for row in rows]

@router.get("/{airport_code}/schedule/outbound", response_model=List[ScheduleEntry])
async def outbound_schedule(airport_code: str):
    # Берем реальные рейсы из таблицы flights, вылетающие из этого аэропорта
    rows = await db.fetch("""
        SELECT 
            ARRAY[EXTRACT(DOW FROM f.scheduled_departure)::int] as days_of_week, 
            f.scheduled_departure::time as scheduled_time, 
            f.route_no as flight_no, 
            r.arrival_airport as point
        FROM bookings.flights f
        JOIN bookings.routes r ON f.route_no = r.route_no AND f.scheduled_departure <@ r.validity
        WHERE r.departure_airport = $1
        ORDER BY f.scheduled_departure
        LIMIT 20
    """, airport_code.upper())
    return [ScheduleEntry(**row) for row in rows]
