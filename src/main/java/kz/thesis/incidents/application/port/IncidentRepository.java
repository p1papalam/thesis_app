package kz.thesis.incidents.application.port;
import java.util.*;
import kz.thesis.incidents.domain.Incident;
public interface IncidentRepository {
    Optional<Incident> find(UUID id);
    List<Incident> list(int limit,int offset);
    void create(Incident incident);
    /** Optimistic update: return false if version changed. Audit belongs to same transaction. */
    boolean updateStatus(UUID id, Incident.Status status, long expectedVersion);
}
