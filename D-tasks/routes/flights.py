from fastapi import APIRouter, Query, HTTPException
from database import db
from models import RouteResponse, FlightSegment
from datetime import date, datetime
from typing import List, Optional

router = APIRouter(prefix="/api/v1/routes", tags=["Flights"])

@router.get("", response_model=List[RouteResponse])
async def search_routes(
    origin: str, 
    destination: str, 
    departure_date: date,
    booking_class: str = Query(..., regex="^(Economy|Comfort|Business)$"),
    max_connections: str = "unbound"
):
    # 1. Разрешаем origin/destination (аэропорт или город)
    async def get_airport_codes(point: str):
        rows = await db.fetch("""
            SELECT airport_code FROM bookings.airports_data 
            WHERE airport_code = $1 OR city ->> 'en' = $1
        """, point)
        return [r['airport_code'] for r in rows]

    origin_codes = await get_airport_codes(origin)
    dest_codes = await get_airport_codes(destination)

    if not origin_codes or not dest_codes:
        raise HTTPException(status_code=404, detail="Origin or destination not found")

    # 2. Ограничение на количество пересадок
    max_hops = 4 # По умолчанию 3 пересадки (4 сегмента)
    if max_connections.isdigit():
        max_hops = int(max_connections) + 1
    elif max_connections == "unbound":
        max_hops = 4

    # 3. Рекурсивный запрос (Recursive CTE) для поиска путей
    # Мы используем наше представление flights_with_prices для получения цен
    query = """
    WITH RECURSIVE path_search AS (
        -- Начальные рейсы (прямые)
        SELECT 
            f.flight_id,
            f.route_no,
            f.scheduled_departure,
            fl.scheduled_arrival,
            f.fare_conditions,
            f.price,
            r.departure_airport,
            r.arrival_airport,
            (SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.departure_airport) as origin_city,
            (SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.arrival_airport) as current_city,
            1 as depth,
            ARRAY[f.flight_id] as path,
            ARRAY[f.price]::numeric[] as prices,
            ARRAY[f.route_no] as routes,
            ARRAY[f.scheduled_departure] as departures,
            ARRAY[fl.scheduled_arrival] as arrivals,
            ARRAY[r.departure_airport]::text[] as dep_airports,
            ARRAY[r.arrival_airport]::text[] as arr_airports,
            ARRAY[(SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.departure_airport)]::text[] as visited_cities
        FROM bookings.flights_with_prices f
        JOIN bookings.flights fl ON f.flight_id = fl.flight_id
        JOIN bookings.routes r ON fl.route_no = r.route_no AND fl.scheduled_departure <@ r.validity
        WHERE r.departure_airport = ANY($1)
          AND f.scheduled_departure::date = $3
          AND f.fare_conditions = $4

        UNION ALL

        -- Добавление пересадок
        SELECT 
            f.flight_id,
            f.route_no,
            f.scheduled_departure,
            fl.scheduled_arrival,
            f.fare_conditions,
            f.price,
            ps.departure_airport,
            r.arrival_airport,
            ps.origin_city,
            (SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.arrival_airport) as current_city,
            ps.depth + 1,
            ps.path || f.flight_id,
            (ps.prices || f.price)::numeric[] as prices,
            ps.routes || f.route_no,
            ps.departures || f.scheduled_departure,
            ps.arrivals || fl.scheduled_arrival,
            (ps.dep_airports || r.departure_airport)::text[] as dep_airports,
            (ps.arr_airports || r.arrival_airport)::text[] as arr_airports,
            ps.visited_cities || (SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.departure_airport)::text
        FROM bookings.flights_with_prices f
        JOIN bookings.flights fl ON f.flight_id = fl.flight_id
        JOIN bookings.routes r ON fl.route_no = r.route_no AND fl.scheduled_departure <@ r.validity
        JOIN path_search ps ON r.departure_airport = ps.arrival_airport
        WHERE ps.depth < $5
          AND NOT (ps.arrival_airport = ANY($2)) -- Остановиться, если уже прилетели
          AND f.scheduled_departure > ps.scheduled_arrival + interval '1 hour'
          AND f.scheduled_departure < ps.scheduled_arrival + interval '24 hours'
          AND f.fare_conditions = $4
          -- Исключаем возвращение в город, где уже были
          AND NOT ((SELECT city ->> 'en' FROM bookings.airports_data WHERE airport_code = r.arrival_airport) = ANY(ps.visited_cities))
          AND NOT (f.flight_id = ANY(ps.path))
    )
    SELECT path, routes, departures, arrivals, prices, fare_conditions, dep_airports, arr_airports
    FROM path_search
    WHERE arrival_airport = ANY($2)
    ORDER BY (SELECT SUM(p) FROM unnest(prices) p);
    """

    results = await db.fetch(query, origin_codes, dest_codes, departure_date, booking_class, max_hops)

    response = []
    for row in results:
        segments = []
        path = row['path']
        routes = row['routes']
        departures = row['departures']
        arrivals = row['arrivals']
        prices = row['prices']
        dep_airports = row['dep_airports']
        arr_airports = row['arr_airports']
        
        for i in range(len(path)):
            segments.append({
                "flight_id": path[i],
                "route_no": routes[i],
                "scheduled_departure": departures[i],
                "scheduled_arrival": arrivals[i],
                "fare_conditions": row['fare_conditions'],
                "price": float(prices[i]),
                "departure_airport": dep_airports[i],
                "arrival_airport": arr_airports[i]
            })
        
        response.append({
            "segments": segments,
            "total_price": sum(float(p) for p in prices),
            "connections": len(path) - 1
        })

    return response
