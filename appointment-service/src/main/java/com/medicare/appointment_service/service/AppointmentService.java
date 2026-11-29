package com.medicare.appointment_service.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.medicare.appointment_service.client.BillingClient;
import com.medicare.appointment_service.client.DoctorClient;
import com.medicare.appointment_service.entity.Appointment;
import com.medicare.appointment_service.repository.AppointmentRepository;

@Service
public class AppointmentService {

    private static final String BOOKED = "BOOKED";
    private static final DateTimeFormatter SLOT_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter TWELVE_HOUR_TIME = new DateTimeFormatterBuilder()
            .parseCaseInsensitive().appendPattern("h:mm a").toFormatter(Locale.ENGLISH);
    private static final DateTimeFormatter TWENTY_FOUR_HOUR_TIME = DateTimeFormatter.ofPattern(
            "H:mm[:ss]", Locale.ROOT);

    private final AppointmentRepository appointmentRepository;
    private final DoctorClient doctorClient;
    private final BillingClient billingClient;
    private final TransactionTemplate transactionTemplate;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            DoctorClient doctorClient,
            BillingClient billingClient,
            PlatformTransactionManager transactionManager) {

        this.appointmentRepository = appointmentRepository;
        this.doctorClient = doctorClient;
        this.billingClient = billingClient;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public Appointment bookAppointment(Appointment appointment) {

        if (!doctorClient.doctorExists(appointment.getDoctorId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Doctor not found"
            );
        }

        Appointment savedAppointment = transactionTemplate.execute(transaction -> {
            checkSlotAvailable(appointment.getDoctorId(), appointment.getAppointmentDate(),
                    appointment.getAppointmentTime(), null);
            appointment.setId(null);
            appointment.setStatus(BOOKED);
            return appointmentRepository.save(appointment);
        });

        billingClient.createBill(
                savedAppointment.getId(),
                savedAppointment.getPatientName(),
                500.0
        );

        return savedAppointment;
    }

    public List<Appointment> getAllAppointments() {
        return appointmentRepository.findAll();
    }

    public Appointment getAppointmentById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(AppointmentService::appointmentNotFound);
    }

    @Transactional
    public Appointment rescheduleAppointment(Long id, LocalDate date, LocalTime time) {
        Appointment appointment = appointmentRepository.findForUpdate(id)
                .orElseThrow(AppointmentService::appointmentNotFound);
        if (!BOOKED.equals(appointment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only booked appointments can be rescheduled");
        }

        String newDate = date.toString();
        String newTime = time.format(SLOT_TIME);
        if (newDate.equals(appointment.getAppointmentDate()) && newTime.equals(appointment.getAppointmentTime())) {
            return appointment;
        }
        if (!LocalDateTime.of(date, time).isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New appointment time must be in the future");
        }

        checkSlotAvailable(appointment.getDoctorId(), newDate, newTime, appointment.getId());
        appointment.setAppointmentDate(newDate);
        appointment.setAppointmentTime(newTime);
        return appointment;
    }

    @Transactional
    public Appointment cancelAppointment(Long id) {
        Appointment appointment = appointmentRepository.findForUpdate(id)
                .orElseThrow(AppointmentService::appointmentNotFound);
        appointment.setStatus("CANCELLED");
        return appointment;
    }

    private void checkSlotAvailable(Long doctorId, String date, String time, Long excludedId) {
        appointmentRepository.lockDoctorSchedule(doctorId);
        String normalizedTime = normalizeTime(time);
        boolean occupied = appointmentRepository.findAppointmentsOnDate(doctorId, date.trim(), BOOKED)
                .stream()
                .anyMatch(appointment -> !Objects.equals(appointment.getId(), excludedId)
                        && normalizedTime.equals(normalizeTime(appointment.getAppointmentTime())));
        if (occupied) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Doctor already has an appointment at this time");
        }
    }

    private static String normalizeTime(String value) {
        String time = value == null ? "" : value.trim();
        for (DateTimeFormatter formatter : List.of(TWENTY_FOUR_HOUR_TIME, TWELVE_HOUR_TIME)) {
            try {
                return LocalTime.parse(time, formatter).format(SLOT_TIME);
            } catch (DateTimeParseException ignored) {
                // Try the other time format before comparing the original value.
            }
        }
        return time;
    }

    private static ResponseStatusException appointmentNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found");
    }
}
