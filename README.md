# MediCare Health Alliances

MediCare is a Spring Boot healthcare backend for managing doctors, booking appointments, and tracking bills. Eureka handles service discovery, and the API Gateway validates JWTs. Doctor, Appointment, and Billing each use a separate PostgreSQL database.

## Added features

- **Appointment rescheduling** moves a booked appointment to a future slot with the same doctor and keeps its original appointment ID and bill. A slot already booked for that doctor returns `409 Conflict`.
- **Downloadable payment receipts** generate a PDF for a paid bill. The receipt includes the bill ID, appointment ID, patient name, amount, and payment status.

## HTTP requests

Start the services locally, then send `POST http://localhost:8084/auth/login` with the demo `username` and `password` as query parameters. Use the returned JWT as a Bearer token for the requests below. Send JSON bodies with `Content-Type: application/json`.

Send these requests to the gateway at `http://localhost:8080`.

| Method | Path | Successful response |
| --- | --- | --- |
| `GET` | `/doctors` | `200 OK` with the doctor list |
| `POST` | `/appointments` | `201 Created` with the appointment ID and `BOOKED` status. Billing creates a ₹500 bill. |
| `PUT` | `/appointments/{appointmentId}/reschedule` | `200 OK` with the updated appointment |
| `GET` | `/bills` | `200 OK` with the bill list. Match a bill by its `appointmentId`. |
| `PUT` | `/bills/{billId}/pay` | `200 OK` with the bill marked `PAID` |
| `GET` | `/bills/{billId}/receipt` | `200 OK` with a downloadable `application/pdf` attachment |

For rescheduling, send the date as `YYYY-MM-DD` and the time as `HH:mm` in 24-hour format. Choose a future slot.

```json
{
  "appointmentDate": "2027-01-15",
  "appointmentTime": "11:30"
}
```

Payment and receipt requests use the bill’s own `id`. They have empty request bodies. In Postman, use **Send and Download** to save the receipt.

### Improved error responses

| Status | When it applies |
| --- | --- |
| `400 Bad Request` | Malformed JSON, invalid fields, or a past rescheduling time |
| `401 Unauthorized` | Incorrect login credentials or a missing or invalid token |
| `404 Not Found` | Doctor, appointment, or bill does not exist |
| `409 Conflict` | Slot is occupied, appointment is cancelled, or the requested receipt is for an unpaid bill |
| `503 Service Unavailable` | Appointment Service cannot reach Doctor Service to validate a booking |

The business services and login endpoint use JSON Problem Details responses for these API errors.
