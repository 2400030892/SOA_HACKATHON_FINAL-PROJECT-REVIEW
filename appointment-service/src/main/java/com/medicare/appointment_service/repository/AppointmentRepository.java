package com.medicare.appointment_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.medicare.appointment_service.entity.Appointment;

import jakarta.persistence.LockModeType;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select appointment from Appointment appointment where appointment.id = :id")
    Optional<Appointment> findForUpdate(@Param("id") Long id);

    // Serialize scheduling for this doctor across all Appointment Service instances.
    @Query(value = "select true from pg_advisory_xact_lock(:doctorId)", nativeQuery = true)
    boolean lockDoctorSchedule(@Param("doctorId") Long doctorId);

    @Query("""
            select appointment from Appointment appointment
            where appointment.doctorId = :doctorId
              and trim(appointment.appointmentDate) = :date
              and appointment.status = :status
            """)
    List<Appointment> findAppointmentsOnDate(
            @Param("doctorId") Long doctorId, @Param("date") String date, @Param("status") String status);
}
