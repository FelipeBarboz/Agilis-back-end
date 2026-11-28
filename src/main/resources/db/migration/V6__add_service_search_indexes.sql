-- Índices para acelerar busca de serviços, destaques e cálculo de disponibilidade
CREATE INDEX IF NOT EXISTS idx_services_store_id ON services(store_id);
CREATE INDEX IF NOT EXISTS idx_services_unit_id ON services(unit_id);
CREATE INDEX IF NOT EXISTS idx_services_category ON services(category);
CREATE INDEX IF NOT EXISTS idx_services_view_count ON services(view_count DESC);

CREATE INDEX IF NOT EXISTS idx_bookings_service_status ON bookings(service_id, status);
CREATE INDEX IF NOT EXISTS idx_bookings_employee_date ON bookings(employee_id, date);

CREATE INDEX IF NOT EXISTS idx_reviews_booking_id ON reviews(booking_id);
CREATE INDEX IF NOT EXISTS idx_service_price_tiers_service_id ON service_price_tiers(service_id);
CREATE INDEX IF NOT EXISTS idx_service_coverage_areas_service_state ON service_coverage_areas(service_id, state);

CREATE INDEX IF NOT EXISTS idx_employee_schedules_store_id ON employee_schedules(store_id);
CREATE INDEX IF NOT EXISTS idx_employee_schedule_slots_schedule_id ON employee_schedule_slots(employee_schedule_id);
CREATE INDEX IF NOT EXISTS idx_store_business_hours_store_id ON store_business_hours(store_id);
