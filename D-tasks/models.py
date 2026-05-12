from pydantic import BaseModel, Field
from typing import List, Optional
from datetime import datetime, time

class City(BaseModel):
    name: str

class Airport(BaseModel):
    airport_code: str
    airport_name: str
    city: str

class ScheduleEntry(BaseModel):
    days_of_week: List[int]
    scheduled_time: time
    flight_no: str
    point: str  # Origin or Destination

class RoutePoint(BaseModel):
    airport_code: str
    airport_name: str
    city: str

class FlightSegment(BaseModel):
    flight_id: int
    route_no: str
    scheduled_departure: datetime
    scheduled_arrival: datetime
    fare_conditions: str
    price: float
    departure_airport: str
    arrival_airport: str

class RouteResponse(BaseModel):
    segments: List[FlightSegment]
    total_price: float
    connections: int

class BookingRequest(BaseModel):
    passenger_id: str
    passenger_name: str
    flight_ids: List[int]
    fare_conditions: List[str]
    outbound: bool = True

class BookingResponse(BaseModel):
    book_ref: str
    ticket_no: str
    total_amount: float

class CheckInRequest(BaseModel):
    ticket_no: str
    flight_id: int

class CheckInResponse(BaseModel):
    boarding_no: int
    seat_no: str
