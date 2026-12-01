package com.monitor.service;

import com.monitor.model.Site;
import com.monitor.model.SiteStatus;
import com.monitor.repository.SiteRepository;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class WebsiteCheckerService {

    private static final Logger log = LoggerFactory.getLogger(WebsiteCheckerService.class);

    private final SiteRepository siteRepository;

    @Value("${monitor.timeout-seconds:15}")
    private int timeoutSeconds;

    @Value("${monitor.user-agent:Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124.0.0.0 Safari/537.36}")
    private String userAgent;

    public WebsiteCheckerService(SiteRepository siteRepository) {
        this.siteRepository = siteRepository;
    }

    public void checkSite(Site site) {
        long startTime = System.currentTimeMillis();
        site.setLastChecked(LocalDateTime.now());

        String targetUrl = (site.getLoginUrl() != null && !site.getLoginUrl().isBlank())
                ? site.getLoginUrl().trim()
                : site.getUrl().trim();

        try {
            // Build SSL-tolerant, cookie-preserving HTTP Client
            CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            HttpClient client = createHttpClient(cookieManager);

            // STEP 1: Fetch initial page
            HttpRequest initialRequest = HttpRequest.newBuilder()
                    .uri(URI.create(targetUrl))
                    .header("User-Agent", userAgent)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .GET()
                    .build();

            HttpResponse<String> initialResponse = client.send(initialRequest, HttpResponse.BodyHandlers.ofString());
            long elapsed = System.currentTimeMillis() - startTime;
            site.setResponseTimeMs(elapsed);
            site.setHttpStatusCode(initialResponse.statusCode());

            if (initialResponse.statusCode() >= 500) {
                site.setStatus(SiteStatus.DOWN);
                site.setLastErrorMessage("Server Error: HTTP " + initialResponse.statusCode() + " (Needs restart)");
                siteRepository.save(site);
                return;
            }

            // STEP 2: Authenticate if credentials provided
            if (site.getUsername() != null && !site.getUsername().isBlank()
                    && site.getPassword() != null && !site.getPassword().isBlank()) {
                performLoginCheck(site, client, cookieManager, targetUrl, initialResponse);
            } else {
                site.setStatus(SiteStatus.HEALTHY);
                site.setLastErrorMessage(null);
            }

        } catch (Exception ex) {
            long elapsed = System.currentTimeMillis() - startTime;
            site.setResponseTimeMs(elapsed);
            site.setHttpStatusCode(0);
            site.setStatus(SiteStatus.DOWN);
            site.setLastErrorMessage("Connection Failed: " + ex.getMessage() + " (Server may be down)");
            log.warn("Check failed for site {}: {}", site.getName(), ex.getMessage());
        }

        siteRepository.save(site);
    }

    private void performLoginCheck(Site site, HttpClient client, CookieManager cookieManager,
                                   String pageUrl, HttpResponse<String> initialResponse) {
        try {
            Document doc = Jsoup.parse(initialResponse.body(), pageUrl);
            Element form = doc.select("form").first();

            String formAction = pageUrl;
            Map<String, String> formData = new LinkedHashMap<>();

            String usernameField = null;
            String passwordField = null;

            if (form != null) {
                // Determine absolute action URL
                String actionAttr = form.attr("action");
                if (actionAttr != null && !actionAttr.isBlank()) {
                    formAction = form.absUrl("action");
                    if (formAction == null || formAction.isBlank()) {
                        formAction = pageUrl;
                    }
                }

                // 1. Collect all hidden inputs (CSRF tokens like _token, csrf_token, __VIEWSTATE, nonce)
                for (Element input : form.select("input[type=hidden]")) {
                    String name = input.attr("name");
                    if (name != null && !name.isBlank()) {
                        String val = input.hasAttr("value") ? input.attr("value") : input.val();
                        formData.put(name, val != null ? val : "");
                    }
                }

                // 2. Identify password field
                Element pwdElem = form.select("input[type=password]").first();
                if (pwdElem != null && pwdElem.hasAttr("name")) {
                    passwordField = pwdElem.attr("name");
                }

                // 3. Identify username / email field
                boolean isEmail = site.getUsername().contains("@");
                Element emailElem = form.select("input[type=email], input[name=email], input[name=user_email]").first();
                Element textElem = form.select("input[type=text], input:not([type])").first();

                if (isEmail && emailElem != null && emailElem.hasAttr("name")) {
                    usernameField = emailElem.attr("name");
                } else if (textElem != null && textElem.hasAttr("name")) {
                    usernameField = textElem.attr("name");
                } else if (emailElem != null && emailElem.hasAttr("name")) {
                    usernameField = emailElem.attr("name");
                }

                // 4. Include submit button if present
                Element submitBtn = form.select("button[type=submit], input[type=submit]").first();
                if (submitBtn != null && submitBtn.hasAttr("name")) {
                    String btnVal = submitBtn.val();
                    formData.put(submitBtn.attr("name"), (btnVal != null && !btnVal.isBlank()) ? btnVal : "Login");
                }
            }

            // Fallbacks
            if (usernameField == null || usernameField.isBlank()) {
                usernameField = site.getUsername().contains("@") ? "email" : "username";
            }
            if (passwordField == null || passwordField.isBlank()) {
                passwordField = "password";
            }

            formData.put(usernameField, site.getUsername());
            formData.put(passwordField, site.getPassword());

            // Build URL-encoded form payload
            String postBody = formData.entrySet().stream()
                    .filter(e -> e.getKey() != null && !e.getKey().isBlank())
                    .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" +
                              URLEncoder.encode(e.getValue() != null ? e.getValue() : "", StandardCharsets.UTF_8))
                    .collect(Collectors.joining("&"));

            // Submit credentials
            HttpRequest postRequest = HttpRequest.newBuilder()
                    .uri(URI.create(formAction))
                    .header("User-Agent", userAgent)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Referer", pageUrl)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .POST(HttpRequest.BodyPublishers.ofString(postBody))
                    .build();

            HttpResponse<String> postResponse = client.send(postRequest, HttpResponse.BodyHandlers.ofString());
            site.setHttpStatusCode(postResponse.statusCode());

            String responseBody = postResponse.body();
            Document postDoc = Jsoup.parse(responseBody);
            String pageTitle = postDoc.title();
            String finalUrl = postResponse.uri().toString();

            // Evaluate Login Success
            boolean loginSucceeded = false;

            if (site.getExpectedKeyword() != null && !site.getExpectedKeyword().isBlank()) {
                String kw = site.getExpectedKeyword().toLowerCase().trim();
                loginSucceeded = responseBody.toLowerCase().contains(kw) || pageTitle.toLowerCase().contains(kw);
            } else {
                // Heuristics:
                // 1. Session cookies established
                // 2. Redirected away from login URL
                // 3. Page body contains logout/signout/welcome/dashboard
                boolean redirectedAway = !finalUrl.equalsIgnoreCase(pageUrl) && !finalUrl.endsWith("/login");
                boolean hasAuthKeywords = responseBody.toLowerCase().contains("logout")
                        || responseBody.toLowerCase().contains("sign out")
                        || responseBody.toLowerCase().contains("welcome")
                        || responseBody.toLowerCase().contains("dashboard");
                boolean hasCookies = !cookieManager.getCookieStore().getCookies().isEmpty();

                loginSucceeded = (redirectedAway && hasCookies) || hasAuthKeywords;
            }

            if (loginSucceeded) {
                site.setStatus(SiteStatus.HEALTHY);
                site.setLastErrorMessage(null);
            } else {
                site.setStatus(SiteStatus.LOGIN_FAILED);
                String hint = (pageTitle != null && !pageTitle.isBlank()) ? pageTitle : postResponse.uri().getPath();
                site.setLastErrorMessage("Landed on: '" + hint + "'. Expected keyword not matched.");
            }

        } catch (Exception e) {
            log.error("Login verification exception for {}", site.getName(), e);
            site.setStatus(SiteStatus.LOGIN_FAILED);
            site.setLastErrorMessage("Login error: " + e.getMessage());
        }
    }

    private HttpClient createHttpClient(CookieManager cookieManager) {
        try {
            TrustManager[] trustAllCerts = new TrustManager[]{
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAllCerts, new SecureRandom());

            return HttpClient.newBuilder()
                    .cookieHandler(cookieManager)
                    .followRedirects(HttpClient.Redirect.ALWAYS)
                    .sslContext(sslContext)
                    .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                    .build();
        } catch (Exception e) {
            return HttpClient.newBuilder()
                    .cookieHandler(cookieManager)
                    .followRedirects(HttpClient.Redirect.ALWAYS)
                    .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                    .build();
        }
    }
}
