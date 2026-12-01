package com.monitor.repository;

import com.monitor.model.Site;
import com.monitor.model.SiteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SiteRepository extends JpaRepository<Site, Long> {
    List<Site> findByStatus(SiteStatus status);
    long countByStatus(SiteStatus status);
}

