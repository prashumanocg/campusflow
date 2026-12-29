package com.campusflow.registration;

import java.util.List;
import java.util.Optional;

import com.campusflow.event.EventResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {

    String SELECT_RESPONSE = "select new com.campusflow.registration.RegistrationResponse(r.registeredAt, "
            + EventResponse.JPQL + ") from Registration r join r.event e join e.organizer o ";

    long countByEventId(long eventId);

    boolean existsByEventIdAndStudentId(long eventId, long studentId);

    Optional<Registration> findByEventIdAndStudentId(long eventId, long studentId);

    /** Returns the number of rows deleted, so two cancellations at once do not both succeed. */
    @Modifying
    @Query("delete from Registration r where r.event.id = :eventId and r.student.id = :studentId")
    int deleteRegistration(long eventId, long studentId);

    @Query(SELECT_RESPONSE + "where e.id = :eventId and r.student.id = :studentId")
    RegistrationResponse findResponse(long eventId, long studentId);

    @Query(SELECT_RESPONSE + "where r.student.id = :studentId order by e.startsAt, e.id")
    List<RegistrationResponse> findAllForStudent(long studentId);

    @Query("""
            select new com.campusflow.registration.RegistrantResponse(s.fullName, s.email, r.registeredAt)
            from Registration r join r.student s
            where r.event.id = :eventId
            order by r.registeredAt, r.id
            """)
    List<RegistrantResponse> findRegistrants(long eventId);
}
