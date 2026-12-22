package nl.hackyourfuture.dojoserver.trainee.employmenthistory;

import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmploymentHistoryRepository extends JpaRepository<EmploymentHistory, String> {
    @EntityGraph(attributePaths = "organisation")
    List<EmploymentHistory> findByTraineeIdOrderByStartDateDescCreatedAtDesc(String traineeId);

    @EntityGraph(attributePaths = "organisation")
    List<EmploymentHistory> findByTraineeIdInOrderByStartDateDescCreatedAtDesc(Collection<String> traineeIds);

    Optional<EmploymentHistory> findByIdAndTraineeId(String id, String traineeId);

    boolean existsByOrganisation(Organisation organisation);

    List<EmploymentHistory> findByOrganisationOrderByStartDateAscCreatedAtAsc(Organisation organisation);
}
