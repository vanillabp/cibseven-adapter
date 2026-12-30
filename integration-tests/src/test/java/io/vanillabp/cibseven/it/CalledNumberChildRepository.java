package io.vanillabp.cibseven.it;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CalledNumberChildRepository extends JpaRepository<CalledNumberChildAggregate, Long> {

}
