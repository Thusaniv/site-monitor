package com.monitor.service;

import com.monitor.model.Site;
import com.monitor.repository.SiteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executors;

@Component
public class SiteScheduler {

    private static final Logger log = LoggerFactory.getLogger(SiteScheduler.class);

    private final SiteRepository siteRepository;
    private final WebsiteCheckerService checkerService;

    public SiteScheduler(SiteRepository siteRepository, WebsiteCheckerService checkerService) {
        this.siteRepository = siteRepository;
        this.checkerService = checkerService;
    }

    // Runs every 5 minutes (300,000 ms) with an initial 5-second delay after startup
    @Scheduled(fixedRateString = "${monitor.check-interval-ms:300000}", initialDelay = 5000)
    public void runScheduledHealthChecks() {
        List<Site> sites = siteRepository.findAll();
        if (sites.isEmpty()) {
            return;
        }

        log.info("Starting automated health and login checks for {} sites...", sites.size());

        // Uses Java 21 Virtual Threads to check all 100 sites in parallel
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Site site : sites) {
                executor.submit(() -> checkerService.checkSite(site));
            }
        }

        log.info("Completed check cycle for {} sites.", sites.size());
    }

    // Manual trigger for instant re-check of all sites
    public void checkAllNow() {
        runScheduledHealthChecks();
    }
}

