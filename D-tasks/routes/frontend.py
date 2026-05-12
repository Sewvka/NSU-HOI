from fastapi import APIRouter, Request, Form, Query
from fastapi.templating import Jinja2Templates
from fastapi.responses import HTMLResponse
from database import db
from datetime import date
from routes.flights import search_routes
from routes.bookings import create_booking, check_in
from models import BookingRequest, CheckInRequest

from routes.locations import list_cities, list_airports
from routes.schedules import inbound_schedule, outbound_schedule

router = APIRouter(tags=["Frontend"])
templates = Jinja2Templates(directory="templates")

@router.get("/airports-list", response_class=HTMLResponse)
async def airports_list_page(request: Request):
    airports = await list_airports()
    # Группируем по городам
    cities_data = {}
    for a in airports:
        if a.city not in cities_data:
            cities_data[a.city] = []
        cities_data[a.city].append(a)
    
    return templates.TemplateResponse(request=request, name="airports_list.html", context={
        "cities_data": cities_data
    })

@router.get("/airports/{airport_code}/schedule", response_class=HTMLResponse)
async def airport_schedule_page(request: Request, airport_code: str):
    inbound = await inbound_schedule(airport_code)
    outbound = await outbound_schedule(airport_code)
    return templates.TemplateResponse(request=request, name="schedule.html", context={
        "airport_code": airport_code.upper(),
        "inbound": inbound,
        "outbound": outbound
    })

@router.get("/", response_class=HTMLResponse)
async def index(request: Request):
    cities = await db.fetch("SELECT DISTINCT city ->> 'en' as name FROM bookings.airports_data ORDER BY name")
    return templates.TemplateResponse(request=request, name="index.html", context={
        "cities": [c['name'] for c in cities]
    })

@router.get("/search", response_class=HTMLResponse)
async def search(
    request: Request,
    origin: str,
    destination: str,
    departure_date: date,
    booking_class: str
):
    routes = await search_routes(origin, destination, departure_date, booking_class)
    return templates.TemplateResponse(request=request, name="results.html", context={
        "origin": origin,
        "destination": destination,
        "departure_date": departure_date,
        "booking_class": booking_class,
        "routes": routes
    })

@router.post("/book-form", response_class=HTMLResponse)
async def book_form(
    request: Request,
    flight_ids: list[int] = Form(...),
    fare_conditions: list[str] = Form(...)
):
    return templates.TemplateResponse(request=request, name="booking.html", context={
        "flight_ids": flight_ids,
        "fare_conditions": fare_conditions
    })

@router.post("/confirm-booking", response_class=HTMLResponse)
async def confirm_booking(
    request: Request,
    passenger_id: str = Form(...),
    passenger_name: str = Form(...),
    flight_ids: list[int] = Form(...),
    fare_conditions: list[str] = Form(...)
):
    booking_req = BookingRequest(
        passenger_id=passenger_id,
        passenger_name=passenger_name,
        flight_ids=flight_ids,
        fare_conditions=fare_conditions
    )
    booking_res = await create_booking(booking_req)
    return templates.TemplateResponse(request=request, name="success.html", context={
        "booking": booking_res
    })

@router.get("/check-in", response_class=HTMLResponse)
async def checkin_page(request: Request, ticket_no: str = Query(None)):
    return templates.TemplateResponse(request=request, name="checkin.html", context={
        "ticket_no": ticket_no
    })

@router.post("/do-checkin", response_class=HTMLResponse)
async def do_checkin(
    request: Request,
    ticket_no: str = Form(...),
    flight_id: int = Form(...)
):
    try:
        checkin_req = CheckInRequest(ticket_no=ticket_no, flight_id=flight_id)
        res = await check_in(checkin_req)
        return templates.TemplateResponse(request=request, name="checkin.html", context={
            "success": res,
            "ticket_no": ticket_no
        })
    except Exception as e:
        return templates.TemplateResponse(request=request, name="checkin.html", context={
            "error": str(e),
            "ticket_no": ticket_no
        })
