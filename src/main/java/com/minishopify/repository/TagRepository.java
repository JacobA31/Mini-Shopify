package com.minishopify.repository;

import com.minishopify.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Database operations for tags.
 */
public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByName(String name);

    // Names of the tags at least one shop uses, A-Z.
    @Query("select distinct t.name from Shop s join s.tags t order by t.name")
    List<String> findNamesInUse();
}
