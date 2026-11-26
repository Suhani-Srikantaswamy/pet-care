#!/usr/bin/env bash
# End-to-end happy path through the API gateway:
#   Security (401 without token) -> register/login (JWT) -> pet -> caretakers
#   -> booking (SYNC calls booking->user & booking->caretaker) -> double-booking / ownership rules
#   -> notification (ASYNC event via RabbitMQ) -> complete + review -> caretaker rating (2nd ASYNC consumer)
set -uo pipefail
source "$(dirname "$0")/common.sh"
require_gateway

c_title "1. SECURITY - authentication is checked at the gateway"
c_step "Call a protected API without a token"
TOKEN="" call GET /api/bookings
c_step "Call with a forged token"
TOKEN="not.a.real.token" call GET /api/bookings

c_title "2. Register + login (user-service issues a JWT)"
EMAIL="owner.$(date +%s)@petcare.com"
TOKEN="" call POST /api/auth/register "{\"name\":\"Asha Rao\",\"email\":\"$EMAIL\",\"password\":\"demo123\",\"phone\":\"9876543210\"}"
TOKEN="" call POST /api/auth/login "{\"email\":\"$EMAIL\",\"password\":\"demo123\"}"
TOKEN=$(echo "$BODY" | json '["token"]')
c_ok "Got JWT: ${TOKEN:0:40}..."

c_title "3. user-service (own DB: user_db) - add a pet"
call POST /api/pets '{"name":"Bruno","species":"Dog","breed":"Labrador","age":3,"specialNeeds":"Needs a walk after meals"}'
PET_ID=$(echo "$BODY" | json '["id"]')

c_title "4. caretaker-service (own DB: caretaker_db) - browse caretakers"
LINES_SHOWN=12 call GET "/api/caretakers?onlyAvailable=true"
CT_ID=$(echo "$BODY" | json '[0]["id"]')

c_title "5. booking-service (own DB: booking_db)"
c_step "SYNCHRONOUS: booking-service calls user-service (pet ownership) and caretaker-service (availability + price) over HTTP (OpenFeign)"
START=$(future_time $((RANDOM % 300 + 5)))
call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":$CT_ID,\"startTime\":\"$START\",\"hours\":3,\"notes\":\"Please feed at 6pm\"}"
BOOKING_ID=$(echo "$BODY" | json '["id"]')

c_step "Business rule: the same caretaker cannot be double-booked for an overlapping slot"
LINES_SHOWN=8 call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":$CT_ID,\"startTime\":\"$START\",\"hours\":1}"

c_step "Security rule: you cannot book a pet that is not yours"
LINES_SHOWN=8 call POST /api/bookings "{\"petId\":999999,\"caretakerId\":$CT_ID,\"startTime\":\"$(future_time 9)\",\"hours\":1}"

c_title "6. ASYNCHRONOUS: booking-service published BOOKING_CREATED to RabbitMQ"
c_step "notification-service (own DB: notification_db) consumed it - check notifications"
sleep 2
call GET /api/notifications

c_title "7. Complete the booking and leave a review"
LINES_SHOWN=6 call GET /api/caretakers/$CT_ID
echo "  rating before: $(echo "$BODY" | json '["rating"]') from $(echo "$BODY" | json '["reviewCount"]') reviews"
call PATCH /api/bookings/$BOOKING_ID/complete
LINES_SHOWN=40 call POST /api/bookings/$BOOKING_ID/review '{"rating":2,"comment":"Arrived late but Bruno was happy"}'
c_step "ASYNCHRONOUS #2: BOOKING_REVIEWED event -> caretaker-service recalculates the rating"
sleep 3
LINES_SHOWN=6 call GET /api/caretakers/$CT_ID
echo "  rating after : $(echo "$BODY" | json '["rating"]') from $(echo "$BODY" | json '["reviewCount"]') reviews"
LINES_SHOWN=12 call GET /api/bookings/reviews/caretaker/$CT_ID

c_title "8. Another booking, then cancel it -> BOOKING_CANCELLED event"
call POST /api/bookings "{\"petId\":$PET_ID,\"caretakerId\":$CT_ID,\"startTime\":\"$(future_time 6)\",\"hours\":1}" >/dev/null
SECOND_ID=$(echo "$BODY" | json '["id"]')
LINES_SHOWN=12 call PATCH /api/bookings/$SECOND_ID/cancel
sleep 2
LINES_SHOWN=40 call GET /api/notifications

c_ok "Demo flow complete"
