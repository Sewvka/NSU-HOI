from fastapi import FastAPI
from database import lifespan
from routes import locations, schedules, flights, bookings, frontend, utils

app = FastAPI(
    title="Flight Reservation System API",
    description="RESTful service for searching flights, bookings, and check-in.",
    version="1.0.0",
    lifespan=lifespan
)

# Подключаем роутеры
app.include_router(locations.router)
app.include_router(schedules.router)
app.include_router(flights.router)
app.include_router(bookings.router)
app.include_router(utils.router)
app.include_router(frontend.router)

@app.get("/")
async def root():
    return {
        "message": "Welcome to Flight Reservation API",
        "docs": "/docs"
    }

if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
