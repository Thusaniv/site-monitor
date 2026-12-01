package com.monitor.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sites")
public class Site {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String url;

    private String loginUrl;
    private String username;
    private String password;

    // Keyword expected in response when login is successful (e.g., "Dashboard", "Welcome", "Logout")
    private String expectedKeyword;

    @Enumerated(EnumType.STRING)
    private SiteStatus status = SiteStatus.PENDING;

    private Integer httpStatusCode;
    private Long responseTimeMs;
    private String lastErrorMessage;
    private LocalDateTime lastChecked;

    public Site() {}

    public Site(String name, String url, String loginUrl, String username, String password, String expectedKeyword) {
        this.name = name;
        this.url = url;
        this.loginUrl = (loginUrl == null || loginUrl.isBlank()) ? url : loginUrl;
        this.username = username;
        this.password = password;
        this.expectedKeyword = expectedKeyword;
        this.status = SiteStatus.PENDING;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getLoginUrl() { return loginUrl; }
    public void setLoginUrl(String loginUrl) { this.loginUrl = loginUrl; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getExpectedKeyword() { return expectedKeyword; }
    public void setExpectedKeyword(String expectedKeyword) { this.expectedKeyword = expectedKeyword; }

    public SiteStatus getStatus() { return status; }
    public void setStatus(SiteStatus status) { this.status = status; }

    public Integer getHttpStatusCode() { return httpStatusCode; }
    public void setHttpStatusCode(Integer httpStatusCode) { this.httpStatusCode = httpStatusCode; }

    public Long getResponseTimeMs() { return responseTimeMs; }
    public void setResponseTimeMs(Long responseTimeMs) { this.responseTimeMs = responseTimeMs; }

    public String getLastErrorMessage() { return lastErrorMessage; }
    public void setLastErrorMessage(String lastErrorMessage) { this.lastErrorMessage = lastErrorMessage; }

    public LocalDateTime getLastChecked() { return lastChecked; }
    public void setLastChecked(LocalDateTime lastChecked) { this.lastChecked = lastChecked; }
}

