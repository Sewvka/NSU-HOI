import random
import string
from fastapi import APIRouter, HTTPException
from database import db
from models import BookingRequest, BookingResponse, CheckInRequest, CheckInResponse

router = APIRouter(prefix="/api/v1", tags=["Bookings"])

def generate_book_ref():
    return ''.join(random.choices(string.ascii_uppercase + string.digits, k=6))

async def generate_unique_ticket_no():
    while True:
        # Стандартный формат в этой БД: 000543 + 7 цифр (всего 13)
        # Но мы можем увеличить количество случайных цифр, если база позволяет текстовые ID
        # Согласно схеме, ticket_no - это text
        ticket_no = "000543" + ''.join(random.choices(string.digits, k=7))
        exists = await db.fetchrow("SELECT 1 FROM bookings.tickets WHERE ticket_no = $1", ticket_no)
        if not exists:
            return ticket_no

@router.post("/bookings", response_model=BookingResponse)
async def create_booking(request: BookingRequest):
    if len(request.flight_ids) != len(request.fare_conditions):
        raise HTTPException(status_code=400, detail="Flight IDs and fare conditions must have the same length")

    book_ref = generate_book_ref()
    ticket_no = await generate_unique_ticket_no()
    total_amount = 0

    # Получаем цены для каждого сегмента
    prices = []
    for fid, fc in zip(request.flight_ids, request.fare_conditions):
        price_row = await db.fetchrow("""
            SELECT price FROM bookings.flights_with_prices 
            WHERE flight_id = $1 AND fare_conditions = $2
        """, fid, fc)
        if not price_row:
            raise HTTPException(status_code=404, detail=f"Price rule not found for flight {fid} and class {fc}")
        prices.append(float(price_row['price']))
    
    total_amount = sum(prices)

    # Выполняем все в транзакции
    async with await db.transaction() as conn:
        async with conn.transaction():
            # 1. Создаем бронирование
            await conn.execute("""
                INSERT INTO bookings.bookings (book_ref, book_date, total_amount)
                VALUES ($1, CURRENT_TIMESTAMP, $2)
            """, book_ref, total_amount)

            # 2. Создаем билет
            await conn.execute("""
                INSERT INTO bookings.tickets (ticket_no, book_ref, passenger_id, passenger_name, outbound)
                VALUES ($1, $2, $3, $4, $5)
            """, ticket_no, book_ref, request.passenger_id, request.passenger_name, request.outbound)

            # 3. Создаем сегменты (связь билета с рейсами)
            for fid, fc, pr in zip(request.flight_ids, request.fare_conditions, prices):
                await conn.execute("""
                    INSERT INTO bookings.segments (ticket_no, flight_id, fare_conditions, price)
                    VALUES ($1, $2, $3, $4)
                """, ticket_no, fid, fc, pr)

    return BookingResponse(book_ref=book_ref, ticket_no=ticket_no, total_amount=total_amount)

@router.post("/check-in", response_model=CheckInResponse)
async def check_in(request: CheckInRequest):
    # 1. Проверяем существование сегмента и получаем класс обслуживания
    segment = await db.fetchrow("""
        SELECT fare_conditions FROM bookings.segments 
        WHERE ticket_no = $1 AND flight_id = $2
    """, request.ticket_no, request.flight_id)
    
    if not segment:
        raise HTTPException(status_code=404, detail="Ticket segment not found")

    # 2. Ищем свободное место того же класса в этом самолете
    # Сначала получаем код самолета для рейса
    flight_info = await db.fetchrow("""
        SELECT r.airplane_code FROM bookings.flights f 
        JOIN bookings.routes r ON f.route_no = r.route_no 
        WHERE f.flight_id = $1
    """, request.flight_id)

    # Находим свободное место
    free_seat = await db.fetchrow("""
        SELECT s.seat_no FROM bookings.seats s
        WHERE s.airplane_code = $1 AND s.fare_conditions = $2
          AND s.seat_no NOT IN (
              SELECT seat_no FROM bookings.boarding_passes WHERE flight_id = $3
          )
        LIMIT 1
    """, flight_info['airplane_code'], segment['fare_conditions'], request.flight_id)

    if not free_seat:
        raise HTTPException(status_code=400, detail="No free seats available for this class")

    # 3. Генерируем boarding_no (просто максимальный + 1 для этого рейса)
    boarding_no_row = await db.fetchrow("""
        SELECT COALESCE(MAX(boarding_no), 0) + 1 as next_no 
        FROM bookings.boarding_passes WHERE flight_id = $1
    """, request.flight_id)
    boarding_no = boarding_no_row['next_no']

    # 4. Выполняем регистрацию
    await db.execute("""
        INSERT INTO bookings.boarding_passes (ticket_no, flight_id, boarding_no, seat_no)
        VALUES ($1, $2, $3, $4)
    """, request.ticket_no, request.flight_id, boarding_no, free_seat['seat_no'])

    return CheckInResponse(boarding_no=boarding_no, seat_no=free_seat['seat_no'])
