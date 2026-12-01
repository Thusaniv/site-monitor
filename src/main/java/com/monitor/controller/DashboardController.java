package com.monitor.controller;

import com.monitor.model.Site;
import com.monitor.model.SiteStatus;
import com.monitor.repository.SiteRepository;
import com.monitor.service.SiteScheduler;
import com.monitor.service.WebsiteCheckerService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
public class DashboardController {

    private final SiteRepository siteRepository;
    private final WebsiteCheckerService checkerService;
    private final SiteScheduler siteScheduler;

    public DashboardController(SiteRepository siteRepository,
                               WebsiteCheckerService checkerService,
                               SiteScheduler siteScheduler) {
        this.siteRepository = siteRepository;
        this.checkerService = checkerService;
        this.siteScheduler = siteScheduler;
    }

    @GetMapping("/")
    public String dashboard(@RequestParam(value = "filter", required = false) String filter, Model model) {
        List<Site> sites;
        if ("DOWN".equalsIgnoreCase(filter)) {
            sites = siteRepository.findByStatus(SiteStatus.DOWN);
        } else if ("LOGIN_FAILED".equalsIgnoreCase(filter)) {
            sites = siteRepository.findByStatus(SiteStatus.LOGIN_FAILED);
        } else if ("HEALTHY".equalsIgnoreCase(filter)) {
            sites = siteRepository.findByStatus(SiteStatus.HEALTHY);
        } else {
            sites = siteRepository.findAll();
        }

        model.addAttribute("sites", sites);
        model.addAttribute("currentFilter", filter == null ? "ALL" : filter.toUpperCase());
        model.addAttribute("totalCount", siteRepository.count());
        model.addAttribute("healthyCount", siteRepository.countByStatus(SiteStatus.HEALTHY));
        model.addAttribute("loginFailedCount", siteRepository.countByStatus(SiteStatus.LOGIN_FAILED));
        model.addAttribute("downCount", siteRepository.countByStatus(SiteStatus.DOWN));

        return "index";
    }

    @PostMapping("/add")
    public String addSite(@RequestParam String name,
                          @RequestParam String url,
                          @RequestParam(required = false) String loginUrl,
                          @RequestParam(required = false) String username,
                          @RequestParam(required = false) String password,
                          @RequestParam(required = false) String expectedKeyword) {
        Site site = new Site(name, url, loginUrl, username, password, expectedKeyword);
        siteRepository.save(site);
        checkerService.checkSite(site); // check immediately on add
        return "redirect:/";
    }

    @PostMapping("/update/{id}")
    public String updateSite(@PathVariable Long id,
                             @RequestParam String name,
                             @RequestParam String url,
                             @RequestParam(required = false) String loginUrl,
                             @RequestParam(required = false) String username,
                             @RequestParam(required = false) String password,
                             @RequestParam(required = false) String expectedKeyword) {
        siteRepository.findById(id).ifPresent(site -> {
            site.setName(name);
            site.setUrl(url);
            site.setLoginUrl((loginUrl == null || loginUrl.isBlank()) ? url : loginUrl);
            site.setUsername(username);
            site.setPassword(password);
            site.setExpectedKeyword(expectedKeyword);
            siteRepository.save(site);
            checkerService.checkSite(site);
        });
        return "redirect:/";
    }

    @PostMapping("/import-csv")
    public String importCsv(@RequestParam("file") MultipartFile file) {
        if (!file.isEmpty()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                boolean isHeader = true;
                while ((line = reader.readLine()) != null) {
                    if (isHeader) { isHeader = false; continue; }
                    String[] tokens = line.split(",", -1);
                    if (tokens.length >= 2) {
                        String name = tokens[0].trim();
                        String url = tokens[1].trim();
                        String loginUrl = tokens.length > 2 ? tokens[2].trim() : "";
                        String username = tokens.length > 3 ? tokens[3].trim() : "";
                        String password = tokens.length > 4 ? tokens[4].trim() : "";
                        String keyword = tokens.length > 5 ? tokens[5].trim() : "";

                        Site site = new Site(name, url, loginUrl, username, password, keyword);
                        siteRepository.save(site);
                    }
                }
                siteScheduler.checkAllNow();
            } catch (Exception e) {
                // handle error
            }
        }
        return "redirect:/";
    }

    @PostMapping("/check-all")
    public String checkAll() {
        siteScheduler.checkAllNow();
        return "redirect:/";
    }

    @PostMapping("/check/{id}")
    public String checkSingle(@PathVariable Long id) {
        siteRepository.findById(id).ifPresent(checkerService::checkSite);
        return "redirect:/";
    }

    @PostMapping("/delete/{id}")
    public String deleteSite(@PathVariable Long id) {
        siteRepository.deleteById(id);
        return "redirect:/";
    }
}

