import psycopg2
from psycopg2 import sql
import sys

# Параметры подключения к БД в Docker
DB_PARAMS = {
    "host": "localhost",
    "port": "5432",
    "database": "demo",
    "user": "postgres",
    "password": "postgres"
}

def run_detailed_research(cur):
    print("="*60)
    print("ЭТАП 1: ИССЛЕДОВАНИЕ ЗАКОНОМЕРНОСТЕЙ ЦЕНООБРАЗОВАНИЯ")
    print("="*60)
    
    # 1. Проверка общего количества пропущенных цен
    cur.execute("""
        SELECT count(*) 
        FROM bookings.flights f 
        LEFT JOIN bookings.segments s ON f.flight_id = s.flight_id 
        WHERE s.price IS NULL;
    """)
    missing = cur.fetchone()[0]
    print(f"[1] Будущих рейсов без записей в segments (нуждаются в правилах): {missing}")

    # 2. Проверка вариативности цены ВНУТРИ одного рейса
    cur.execute("""
        SELECT count(*) FROM (
            SELECT flight_id, fare_conditions 
            FROM bookings.segments 
            GROUP BY flight_id, fare_conditions 
            HAVING COUNT(DISTINCT price) > 1
        ) AS sub;
    """)
    intra_flight = cur.fetchone()[0]
    print(f"[2] Рейсов с разной ценой для одного класса (intra-flight variability): {intra_flight}")
    print("    Вывод: Цена строго фиксирована для (flight_id + fare_conditions).")

    # 3. Анализ изменения цен при смене периода validity (на примере PG0001)
    print("\n[3] Анализ изменения цен по месяцам (периодам validity) для маршрута PG0001:")
    cur.execute("""
        SELECT 
            fare_conditions, 
            date_trunc('month', f.scheduled_departure)::date as month, 
            price 
        FROM bookings.flights f 
        JOIN bookings.segments s ON f.flight_id = s.flight_id 
        WHERE f.route_no = 'PG0001' 
        GROUP BY fare_conditions, month, price 
        ORDER BY month, fare_conditions;
    """)
    rows = cur.fetchall()
    print(f"{'Класс':<12} | {'Месяц':<12} | {'Цена':<10}")
    print("-" * 40)
    for row in rows:
        print(f"{row[0]:<12} | {str(row[1]):<12} | {row[2]:<10.2f}")
    print("    Вывод: Цены меняются при переходе в новый месяц (новый период validity).")

    # 4. Проверка зависимости цены от дня недели (Day of Week)
    print("\n[4] Проверка зависимости цены от дня недели (DOW) внутри одного месяца:")
    cur.execute("""
        SELECT 
            f.route_no, 
            s.fare_conditions, 
            EXTRACT(DOW FROM f.scheduled_departure) as dow, 
            MIN(s.price) as min_p, 
            MAX(s.price) as max_p,
            COUNT(DISTINCT s.price) as unique_prices
        FROM bookings.flights f 
        JOIN bookings.segments s ON f.flight_id = s.flight_id 
        WHERE f.route_no = 'PG0001' 
          AND f.scheduled_departure >= '2025-10-01' AND f.scheduled_departure < '2025-11-01'
        GROUP BY f.route_no, s.fare_conditions, dow
        ORDER BY s.fare_conditions, dow;
    """)
    rows = cur.fetchall()
    has_dow_variation = any(row[5] > 1 for row in rows)
    print(f"    Вариативность внутри месяца по дням недели для PG0001: {'ЕСТЬ' if has_dow_variation else 'НЕТ'}")
    if not has_dow_variation:
        print("    Вывод: День недели не влияет на цену внутри одного периода validity.")

def setup_pricing_table(cur):
    print("\n" + "="*60)
    print("ЭТАП 2: ФОРМИРОВАНИЕ ТАБЛИЦЫ ПРАВИЛ (PRICING RULES)")
    print("="*60)
    
    # Добавляем UNIQUE constraint в routes для Foreign Key
    cur.execute("""
        DO $$ 
        BEGIN 
            IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'routes_route_no_validity_key') THEN
                ALTER TABLE bookings.routes ADD CONSTRAINT routes_route_no_validity_key UNIQUE (route_no, validity);
            END IF;
        END $$;
    """)
    
    cur.execute("DROP TABLE IF EXISTS bookings.pricing_rules CASCADE;")
    cur.execute("""
        CREATE TABLE bookings.pricing_rules (
            route_no text NOT NULL,
            fare_conditions text NOT NULL,
            validity tstzrange NOT NULL,
            price numeric(10,2) NOT NULL,
            PRIMARY KEY (route_no, fare_conditions, validity),
            FOREIGN KEY (route_no, validity) REFERENCES bookings.routes (route_no, validity)
        );
    """)
    
    # Сбор уникальных цен для каждого периода
    cur.execute("""
        INSERT INTO bookings.pricing_rules (route_no, fare_conditions, validity, price)
        SELECT DISTINCT r.route_no, s.fare_conditions, r.validity, s.price
        FROM bookings.routes r
        JOIN bookings.flights f ON r.route_no = f.route_no 
            AND f.scheduled_departure <@ r.validity
        JOIN bookings.segments s ON f.flight_id = s.flight_id
        ON CONFLICT DO NOTHING;
    """)
    print(f"Таблица pricing_rules создана. Загружено уникальных правил: {cur.rowcount}")

def create_pricing_view(cur):
    print("\n" + "="*60)
    print("ЭТАП 3: СОЗДАНИЕ ИНТЕРФЕЙСА ДЛЯ ПОЛУЧЕНИЯ ЦЕН")
    print("="*60)
    cur.execute("""
        CREATE OR REPLACE VIEW bookings.flights_with_prices AS
        SELECT 
            f.flight_id,
            f.route_no,
            f.scheduled_departure,
            pr.fare_conditions,
            pr.price
        FROM bookings.flights f
        JOIN bookings.routes r ON f.route_no = r.route_no 
            AND f.scheduled_departure <@ r.validity
        JOIN bookings.pricing_rules pr ON r.route_no = pr.route_no 
            AND r.validity = pr.validity;
    """)
    print("Представление bookings.flights_with_prices создано.")
    print("Теперь можно получить цену для любого рейса простым запросом.")

def main():
    try:
        conn = psycopg2.connect(**DB_PARAMS)
        cur = conn.cursor()

        run_detailed_research(cur)
        setup_pricing_table(cur)
        create_pricing_view(cur)

        conn.commit()
        print("\n" + "="*60)
        print("ВОССТАНОВЛЕНИЕ ЦЕН ЗАВЕРШЕНО УСПЕШНО")
        print("="*60)
        
    except Exception as e:
        print(f"\nОШИБКА: {e}")
        if 'conn' in locals(): conn.rollback()
    finally:
        if 'cur' in locals(): cur.close()
        if 'conn' in locals(): conn.close()

if __name__ == "__main__":
    main()
