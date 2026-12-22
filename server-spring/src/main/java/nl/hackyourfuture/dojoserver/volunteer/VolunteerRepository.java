package nl.hackyourfuture.dojoserver.volunteer;

import nl.hackyourfuture.dojoserver.partner.organisation.Organisation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VolunteerRepository extends JpaRepository<Volunteer, String>, JpaSpecificationExecutor<Volunteer> {
    // The company's name comes from the organisation, so it is joined in, also for the search.
    @Override
    @EntityGraph(attributePaths = "organisation")
    List<Volunteer> findAll();

    @Override
    @EntityGraph(attributePaths = "organisation")
    Page<Volunteer> findAll(Specification<Volunteer> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "organisation")
    Optional<Volunteer> findById(String id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByOrganisation(Organisation organisation);

    List<Volunteer> findByOrganisation(Organisation organisation, Sort sort);
}
