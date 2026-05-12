from fastapi import APIRouter, HTTPException
from database import db
from models import City, Airport
from typing import List

router = APIRouter(prefix="/api/v1", tags=["Locations"])

@router.get("/cities", response_model=List[str])
async def list_cities():
    rows = await db.fetch("SELECT DISTINCT city ->> 'en' as city_name FROM bookings.airports_data ORDER BY city_name")
    return [row['city_name'] for row in rows]

@router.get("/airports", response_model=List[Airport])
async def list_airports():
    rows = await db.fetch("""
        SELECT airport_code, airport_name ->> 'en' as airport_name, city ->> 'en' as city 
        FROM bookings.airports_data 
        ORDER BY city, airport_name
    """)
    return [Airport(**row) for row in rows]

@router.get("/cities/{city_name}/airports", response_model=List[Airport])
async def list_city_airports(city_name: str):
    rows = await db.fetch("""
        SELECT airport_code, airport_name ->> 'en' as airport_name, city ->> 'en' as city 
        FROM bookings.airports_data 
        WHERE city ->> 'en' = $1
    """, city_name)
    if not rows:
        raise HTTPException(status_code=404, detail="City not found or has no airports")
    return [Airport(**row) for row in rows]
