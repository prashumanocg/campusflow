package com.campusflow.saved;

import java.util.List;

import com.campusflow.event.EventResponse;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

interface SavedEventRepository extends Repository<SavedEvent, Long> {

    /** Saves a visible event. Returns 0 if it was already saved or is not visible. */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO saved_events (student_id, event_id, saved_at)
            SELECT :studentId, id, now() FROM events WHERE id = :eventId AND status <> 'DRAFT'
            ON CONFLICT (student_id, event_id) DO NOTHING
            """)
    int save(long studentId, long eventId);

    @Transactional
    @Modifying
    @Query("delete from SavedEvent s where s.student.id = :studentId and s.event.id = :eventId")
    void delete(long studentId, long eventId);

    @Query("select " + EventResponse.JPQL + """
             from SavedEvent s join s.event e join e.organizer o
            where s.student.id = :studentId
            order by s.savedAt desc, s.id desc
            """)
    List<EventResponse> findAllForStudent(long studentId);
}
