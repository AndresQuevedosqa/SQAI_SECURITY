package com.kraken.tests;

import com.kraken.core.engine.selfhealing.HealeniumResponseAdapter;
import com.kraken.core.engine.selfhealing.SelfHealingAliasDictionary;
import com.kraken.core.engine.selfhealing.HeuristicDomSelfHealingStrategy;
import com.kraken.core.engine.selfhealing.SelfHealingLocatorStagingService;
import com.kraken.core.engine.selfhealing.SelfHealingScopeGuard;
import com.kraken.core.engine.selfhealing.StagedHealedLocator;
import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.epam.healenium.SelfHealingDriver;
import com.kraken.enums.SelfHealingConstants;
import io.cucumber.java.en.*;
import org.junit.jupiter.api.Assertions;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.firefox.FirefoxOptions;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import org.apache.commons.io.FileUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WebTest {

    private final HeuristicDomSelfHealingStrategy heuristicDomSelfHealingStrategy =
            new HeuristicDomSelfHealingStrategy(new HealeniumResponseAdapter());
    private final SelfHealingScopeGuard selfHealingScopeGuard = new SelfHealingScopeGuard();
    private final SelfHealingLocatorStagingService selfHealingLocatorStagingService = new SelfHealingLocatorStagingService();

    /**
     * Abre el navegador apuntando a la URL indicada.
     */
    @Given("Abro el navegador en {string}")
    public void abroElNavegadorEn(String url) throws MalformedURLException {
        System.out.println("Abriendo el navegador en la URL: " + url);

        String remoteUrl = resolveRemoteUrl();
        System.out.println("Conectando con Selenium Grid en: " + remoteUrl);

        String browser = System.getProperty("kraken.browser", "chrome").toLowerCase(Locale.ROOT);
        System.out.println("Browser solicitado para la ejecución: " + browser);

        RemoteWebDriver remoteWebDriver;
        if ("firefox".equals(browser)) {
            remoteWebDriver = new RemoteWebDriver(new URL(remoteUrl), buildFirefoxOptions());
        } else {
            remoteWebDriver = new RemoteWebDriver(new URL(remoteUrl), buildChromeOptions());
        }

        WebDriver driverToUse = remoteWebDriver;
        if (isHealeniumEnabled() && isHealeniumBackendAvailable()) {
            try {
                driverToUse = SelfHealingDriver.create(remoteWebDriver);
                System.out.println("Healenium habilitado: usando SelfHealingDriver");
            } catch (Exception ex) {
                System.err.println("No fue posible inicializar Healenium; se usa RemoteWebDriver. Motivo: " + ex.getMessage());
            }
        } else if (isHealeniumEnabled()) {
            System.err.println("Healenium habilitado pero backend no disponible. Activando fallback HEURISTIC_DOM.");
        }

        DriverManager.setDriver(driverToUse);
        DriverManager.getDriver().get(url);
    }

    private boolean isHealeniumEnabled() {
        String value = System.getenv("HEALENIUM_ENABLED");
        if (value == null || value.isBlank()) {
            value = System.getProperty("healenium.enabled", "false");
        }
        return Boolean.parseBoolean(value);
    }

    private boolean isHealeniumBackendAvailable() {
        String backendUrl = System.getenv("HEALENIUM_BACKEND_URL");
        if (backendUrl == null || backendUrl.isBlank()) {
            backendUrl = System.getProperty("healenium.backend.url", "http://localhost:7878");
        }

        String healthUrl = buildHealthUrl(backendUrl);
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(new URL(healthUrl).toURI())
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            return response.statusCode() >= 200 && response.statusCode() < 400;
        } catch (Exception ex) {
            System.err.println("Healenium backend no disponible en " + healthUrl + ". Motivo: " + ex.getMessage());
            return false;
        }
    }

    private String buildHealthUrl(String baseUrl) {
        if (baseUrl.endsWith("/")) {
            return baseUrl + "actuator/health";
        }
        return baseUrl + "/actuator/health";
    }

    // 1a) Ventana (ms) para reintentar el localizador ORIGINAL antes de invocar self-healing.
    //     Configurable por env var SELFHEALING_ORIGINAL_RETRY_MS (default 2500, rango 0..30000).
    private static final long ORIGINAL_RETRY_MS = resolveLongEnv("SELFHEALING_ORIGINAL_RETRY_MS", 2500L, 0L, 30000L);
    private static final long ORIGINAL_RETRY_POLL_MS = 250L;

    private static long resolveLongEnv(String name, long def, long min, long max) {
        String v = System.getenv(name);
        if (v != null && !v.isBlank()) {
            try {
                long n = Long.parseLong(v.trim());
                if (n >= min && n <= max) {
                    return n;
                }
            } catch (NumberFormatException ignored) {
                // valor invalido -> usar default
            }
        }
        return def;
    }

    private static boolean resolveBoolEnv(String name, boolean def) {
        String v = System.getenv(name);
        if (v != null && !v.isBlank()) {
            String t = v.trim().toLowerCase(Locale.ROOT);
            if (t.equals("true") || t.equals("1") || t.equals("yes")) {
                return true;
            }
            if (t.equals("false") || t.equals("0") || t.equals("no")) {
                return false;
            }
        }
        return def;
    }

    private static final boolean ENFORCE_ELEMENT_KIND =
            resolveBoolEnv("SELFHEALING_ENFORCE_ELEMENT_KIND", true);
    private static final boolean SKIP_POSITIONAL_XPATH_APPLY =
            resolveBoolEnv("SELFHEALING_SKIP_POSITIONAL_XPATH_APPLY", true);
    private static final Set<String> CLICKABLE_TAGS = Set.of("a", "button");
    private static final Set<String> FIELD_TAGS = Set.of("input", "textarea", "select");

    private String expectedElementKind(ParsedLocator parsed) {
        if (parsed == null || !"xpath".equalsIgnoreCase(parsed.type)) {
            return null;
        }
        return extractLastXpathTag(parsed.value);
    }

    private String extractLastXpathTag(String xpath) {
        if (xpath == null) {
            return null;
        }
        String last = xpath;
        int slash = last.lastIndexOf('/');
        if (slash >= 0) {
            last = last.substring(slash + 1);
        }
        int bracket = last.indexOf('[');
        if (bracket >= 0) {
            last = last.substring(0, bracket);
        }
        last = last.trim().toLowerCase(Locale.ROOT);
        if (last.isEmpty() || last.equals("*") || !last.matches("[a-z][a-z0-9]*")) {
            return null;
        }
        return last;
    }

    private boolean isCompatibleKind(String expected, String candidate) {
        if (expected == null || expected.isBlank()) {
            return true;
        }
        if (expected.equals(candidate)) {
            return true;
        }
        if (CLICKABLE_TAGS.contains(expected) && CLICKABLE_TAGS.contains(candidate)) {
            return true;
        }
        if (FIELD_TAGS.contains(expected) && FIELD_TAGS.contains(candidate)) {
            return true;
        }
        return false;
    }

    private boolean isPositionalXpath(By locator) {
        String s = locator == null ? "" : locator.toString();
        if (!s.startsWith("By.xpath:")) {
            return false;
        }
        String v = s.substring("By.xpath:".length()).trim();
        boolean hasAnchor = v.contains("@id") || v.contains("@name") || v.contains("text()")
                || v.contains("@data-testid") || v.contains("@aria-label")
                || v.contains("@placeholder") || v.matches(".*@[a-zA-Z-]+=.*");
        return !hasAnchor;
    }

    private WebElement retryOriginalLocator(WebDriver driver, By locator, long budgetMs) {
        long deadline = System.currentTimeMillis() + budgetMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                WebElement el = driver.findElement(locator);
                if (el != null) {
                    return el;
                }
            } catch (NoSuchElementException | StaleElementReferenceException ignored) {
                // sigue reintentando hasta agotar el presupuesto
            }
            try {
                Thread.sleep(ORIGINAL_RETRY_POLL_MS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return null;
    }

    private WebElement findElementWithHealing(By locator) {
        WebDriver driver = DriverManager.getDriver();
        try {
            return driver.findElement(locator);
        } catch (NoSuchElementException originalEx) {
            if (!DriverManager.isSelfHealingEnabled()) {
                throw originalEx;
            }

            // 1a) Reintenta el localizador ORIGINAL antes de sanar: un elemento lento-pero-valido
            //     debe resolverse por su propio localizador, NO curarse (ni reescribirse en el feature).
            WebElement originalRetried = retryOriginalLocator(driver, locator, ORIGINAL_RETRY_MS);
            if (originalRetried != null) {
                return originalRetried; // aparecio el localizador bueno -> sin heal ni stage
            }

            if (!selfHealingScopeGuard.canHeal(locator)) {
                throw originalEx;
            }

            SelfHealingResultDTO healingResult = heuristicDomSelfHealingStrategy.heal(
                    locator.toString(),
                    buildDomCandidates(locator));

            HealedLocatorDTO selected = healingResult.getLocatorSeleccionado();
            if (healingResult.getAlternativas() != null) {
                System.out.println("[SelfHealing DEBUG] Candidates for " + locator + ":");
                for (com.kraken.dto.responses.v1.HealedLocatorDTO alt : healingResult.getAlternativas()) {
                    System.out.println("  - " + alt.getTipo() + "=" + alt.getValor() + " score=" + alt.getScoreConfianza());
                }
            }
            if (selected == null) {
                throw originalEx;
            }

            List<HealedLocatorDTO> orderedAlternatives = new ArrayList<>();
            orderedAlternatives.add(selected);
            if (healingResult.getAlternativas() != null) {
                for (HealedLocatorDTO alt : healingResult.getAlternativas()) {
                    if (alt == null || (selected == alt)) {
                        continue;
                    }
                    if (selected.getTipo() != null && selected.getValor() != null
                            && selected.getTipo().equalsIgnoreCase(alt.getTipo())
                            && selected.getValor().equals(alt.getValor())) {
                        continue;
                    }
                    orderedAlternatives.add(alt);
                }
            }

            for (HealedLocatorDTO candidate : orderedAlternatives) {
                if (candidate == null) {
                    continue;
                }

                // If alternative equals original locator, prefer trying other candidates first.
                if (orderedAlternatives.size() > 1 && isSameAsOriginal(locator, candidate)) {
                    continue;
                }

                By healedBy = toBy(candidate.getTipo(), candidate.getValor());
                if (healedBy == null) {
                    continue;
                }

                try {
                    System.out.println("Self-healing aplicado. Locator original: " + locator +
                            " | Locator healed: " + candidate.getTipo() + "=" + candidate.getValor());
                    WebElement healedElement = driver.findElement(healedBy);
                    stageHealedLocator(locator, healingResult, candidate);
                    return healedElement;
                } catch (NoSuchElementException ignored) {
                    // Try next alternative candidate.
                }
            }

            throw originalEx;
        }
    }

    private boolean isSameAsOriginal(By originalLocator, HealedLocatorDTO candidate) {
        if (originalLocator == null || candidate == null) {
            return false;
        }

        String locatorText = originalLocator.toString();
        if (locatorText == null || locatorText.isBlank()) {
            return false;
        }

        ParsedLocator parsed = parseLocator(locatorText);
        if (parsed == null || parsed.type == null || parsed.value == null) {
            return false;
        }

        String candidateType = candidate.getTipo() == null ? "" : candidate.getTipo().trim().toLowerCase(Locale.ROOT);
        String parsedType = parsed.type.trim().toLowerCase(Locale.ROOT);
        String candidateValue = candidate.getValor() == null ? "" : candidate.getValor().trim();
        String parsedValue = parsed.value.trim();

        return parsedType.equals(candidateType) && parsedValue.equals(candidateValue);
    }

    private void stageHealedLocator(By originalLocator,
                                    SelfHealingResultDTO healingResult,
                                    HealedLocatorDTO selected) {
        String executionId = DriverManager.getExecutionId();
        if (executionId == null || selected == null) {
            return;
        }

        // (2) No PERSISTIR heals de xpath posicional puro (sin @id/@name/texto/atributo): no hay
        //     ancla fiable -> el heal se usa en runtime pero no debe reescribir el .feature.
        if (SKIP_POSITIONAL_XPATH_APPLY && isPositionalXpath(originalLocator)) {
            return;
        }

        selfHealingLocatorStagingService.stage(StagedHealedLocator.builder()
                .executionId(executionId)
                .testAutomationName(DriverManager.getTestAutomationName())
                .originalLocator(originalLocator == null ? null : originalLocator.toString())
                .healedLocatorType(selected.getTipo())
                .healedLocatorValue(selected.getValor())
                .scoreConfianza(selected.getScoreConfianza())
                .source(healingResult == null ? SelfHealingConstants.SOURCE_AI : healingResult.getSource())
                .strategy(healingResult == null ? null : healingResult.getEstrategia())
                .stagedAt(java.time.LocalDateTime.now())
                .build());
    }

    private By toBy(String tipo, String valor) {
        if (tipo == null || valor == null || valor.isBlank()) {
            return null;
        }
        String normalizedType = tipo.trim().toLowerCase(Locale.ROOT);
        return switch (normalizedType) {
            case "id" -> By.id(valor);
            case "name" -> By.name(valor);
            case "css", "css selector" -> By.cssSelector(valor);
            case "xpath" -> By.xpath(valor);
            case "linktext", "link text" -> By.linkText(valor);
            case "partiallinktext", "partial link text" -> By.partialLinkText(valor);
            default -> null;
        };
    }

    private List<Map<String, Object>> buildDomCandidates(By originalLocator) {
        Map<String, Map<String, Object>> candidatesByKey = new LinkedHashMap<>();
        String locatorAsText = originalLocator == null ? "" : originalLocator.toString();

        ParsedLocator parsed = parseLocator(locatorAsText);
        if (parsed == null || parsed.value == null || parsed.value.isBlank()) {
            return List.of();
        }

        String value = parsed.value.trim();
        switch (parsed.type) {
            case "id" -> {
                addCandidate(candidatesByKey, "id", value, true, true);
                addCandidate(candidatesByKey, "css", "#" + escapeCssId(value), true, true);
                addCandidate(candidatesByKey, "xpath", "//*[@id='" + value + "']", true, true);
                addCandidate(candidatesByKey, "name", value, false, true);
            }
            case "name" -> {
                addCandidate(candidatesByKey, "name", value, false, true);
                addCandidate(candidatesByKey, "css", "[name='" + value + "']", false, true);
                addCandidate(candidatesByKey, "xpath", "//*[@name='" + value + "']", false, true);
            }
            case "css" -> addCandidate(candidatesByKey, "css", value, false, true);
            case "xpath" -> {
                addCandidate(candidatesByKey, "xpath", value, false, false);
                for (String xpathVariant : buildXPathRecoveryCandidates(value)) {
                    addCandidate(candidatesByKey, "xpath", xpathVariant, false, false);
                }
            }
            default -> addCandidate(candidatesByKey, parsed.type, value, false, false);
        }

        mergeRuntimeDomCandidates(candidatesByKey, parsed);
        return new ArrayList<>(candidatesByKey.values());
    }

    private void addCandidate(Map<String, Map<String, Object>> candidatesByKey,
                              String tipo,
                              String valor,
                              boolean unique,
                              boolean stable) {
        if (tipo == null || valor == null || valor.isBlank()) {
            return;
        }

        String key = tipo.trim().toLowerCase(Locale.ROOT) + "::" + valor.trim();
        Map<String, Object> map = candidatesByKey.computeIfAbsent(key, ignored -> new HashMap<>());
        map.put("tipo", tipo);
        map.put("valor", valor);
        map.put("unique", unique);
        map.put("stable", stable);
    }

    private void mergeRuntimeDomCandidates(Map<String, Map<String, Object>> candidatesByKey, ParsedLocator parsed) {
        for (Map<String, Object> node : inspectRuntimeDomNodes()) {
            if (node == null || node.isEmpty()) {
                continue;
            }

            boolean visible = asBoolean(node.get("visible"));
            boolean editable = asBoolean(node.get("editable"));
            boolean clickable = asBoolean(node.get("clickable"));

            addDomAttributeCandidate(candidatesByKey, parsed, "id", asString(node.get("id")), true, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "name", asString(node.get("name")), false, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "css", asCssIdSelector(asString(node.get("id"))), true, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "css", asNameSelector(asString(node.get("name"))), false, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "css", asDataTestIdSelector(asString(node.get("dataTestId"))), true, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "xpath", asIdXpath(asString(node.get("id"))), true, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "xpath", asNameXpath(asString(node.get("name"))), false, true, visible, editable, clickable, node);
            addDomAttributeCandidate(candidatesByKey, parsed, "xpath", asDataTestIdXpath(asString(node.get("dataTestId"))), true, true, visible, editable, clickable, node);
        }
    }

    private void addDomAttributeCandidate(Map<String, Map<String, Object>> candidatesByKey,
                                          ParsedLocator parsed,
                                          String tipo,
                                          String valor,
                                          boolean unique,
                                          boolean stable,
                                          boolean visible,
                                          boolean editable,
                                          boolean clickable,
                                          Map<String, Object> node) {
        if (valor == null || valor.isBlank()) {
            return;
        }

        int score = scoreDomCandidate(parsed, valor, node, tipo);
        if (score < 55) {
            return;
        }

        String key = tipo.trim().toLowerCase(Locale.ROOT) + "::" + valor.trim();
        Map<String, Object> map = candidatesByKey.computeIfAbsent(key, ignored -> new HashMap<>());
        map.put("tipo", tipo);
        map.put("valor", valor);
        map.put("unique", unique);
        map.put("stable", stable);
        map.put("visible", visible);
        map.put("editable", editable);
        map.put("clickable", clickable);
        map.put("semanticMatch", score >= 75);
        Integer existingScore = asInteger(map.get("score"));
        if (existingScore == null || score > existingScore) {
            map.put("score", score);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> inspectRuntimeDomNodes() {
        WebDriver driver = DriverManager.getDriver();
        if (!(driver instanceof JavascriptExecutor javascriptExecutor)) {
            return Collections.emptyList();
        }

        String script = """
                const all = Array.from(document.querySelectorAll('input, textarea, select, button, a, [id], [name], [data-testid], [aria-label], [placeholder], [role]'));
                const isInteractive = el => ['input','textarea','select','button','a'].includes((el.tagName || '').toLowerCase())
                  || el.hasAttribute('data-testid') || el.hasAttribute('name') || !!el.id;
                all.sort((a, b) => (isInteractive(b) ? 1 : 0) - (isInteractive(a) ? 1 : 0));
                return all.slice(0, 800).map(el => {
                  const style = window.getComputedStyle(el);
                  const rect = el.getBoundingClientRect();
                  const visible = style.visibility !== 'hidden' && style.display !== 'none' && rect.width > 0 && rect.height > 0;
                  const editable = ['input','textarea','select'].includes((el.tagName || '').toLowerCase()) && !el.readOnly && !el.disabled;
                  const clickable = !el.disabled && (
                    ['button','a'].includes((el.tagName || '').toLowerCase()) ||
                    (el.getAttribute('role') || '').toLowerCase() === 'button' ||
                    typeof el.onclick === 'function'
                  );
                  const inFooter = !!el.closest('footer, [role="contentinfo"]');
                  let ctx = [];
                  const form = el.closest('form');
                  if (form) { ctx.push(form.id || '', form.getAttribute('name') || '', form.getAttribute('action') || ''); }
                  let p = el.parentElement, depth = 0;
                  while (p && depth < 4) {
                    if (p.id) ctx.push(p.id);
                    if (typeof p.className === 'string') ctx.push(p.className);
                    p = p.parentElement; depth++;
                  }
                  return {
                    id: el.id || '',
                    name: el.getAttribute('name') || '',
                    dataTestId: el.getAttribute('data-testid') || '',
                    ariaLabel: el.getAttribute('aria-label') || '',
                    placeholder: el.getAttribute('placeholder') || '',
                    text: (el.innerText || el.textContent || '').trim().slice(0, 120),
                    tagName: (el.tagName || '').toLowerCase(),
                    inputType: (el.getAttribute('type') || '').toLowerCase(),
                    role: (el.getAttribute('role') || '').toLowerCase(),
                    visible,
                    editable,
                    clickable,
                    inFooter,
                    context: ctx.join(' ').toLowerCase().slice(0, 250)
                  };
                });
                """;

        Object raw = javascriptExecutor.executeScript(script);
        if (!(raw instanceof List<?> list)) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> candidate = new HashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    candidate.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                result.add(candidate);
            }
        }
        return result;
    }

    private int scoreDomCandidate(ParsedLocator parsed, String candidateValue, Map<String, Object> node, String locatorType) {
        String original = resolveComparableLocatorValue(parsed);
        if (original == null || original.isBlank()) {
            return 0;
        }

        Set<String> originalTokens = tokenizeIdentifier(original);
        Set<String> candidateTokens = collectNodeTokens(node);
        Set<String> candidateIntentTokens = collectIntentNodeTokens(node);
        boolean expectsPasswordField = hasPasswordIntent(originalTokens);
        boolean expectsEmailField = hasEmailIntent(originalTokens);

        if (isGenericContainerCandidate(candidateValue, node) && (expectsPasswordField || expectsEmailField)) {
            return 0;
        }

        // (1) No sanar cruzando clase de elemento: si el localizador original es un xpath con
        //     tag concreto (p.ej. termina en /a), solo aceptar candidatos de clase compatible.
        String expectedKind = expectedElementKind(parsed);
        if (ENFORCE_ELEMENT_KIND && expectedKind != null) {
            String candTag = normalizeForComparison(asString(node.get("tagName")));
            if (!isCompatibleKind(expectedKind, candTag)) {
                return 0;
            }
        }

        int score = 0;
        String normalizedOriginal = normalizeForComparison(original);
        String normalizedCandidate = normalizeForComparison(candidateValue);

        if (normalizedOriginal.equals(normalizedCandidate)) {
            score += 100;
        } else {
            if (normalizedCandidate.contains(normalizedOriginal) || normalizedOriginal.contains(normalizedCandidate)) {
                score += 35;
            }
            score += commonPrefixScore(normalizedOriginal, normalizedCandidate);
            score += tokenOverlapScore(originalTokens, tokenizeIdentifier(candidateValue));
            score += semanticAliasScore(originalTokens, candidateTokens);
        }

        if (asBoolean(node.get("visible"))) {
            score += 8;
        }
        if (asBoolean(node.get("editable"))) {
            score += 8;
        }
        if (asBoolean(node.get("clickable"))) {
            score += 6;
        }

        if ("id".equalsIgnoreCase(locatorType) || "name".equalsIgnoreCase(locatorType)) {
            score += 10;
        }
        if ("xpath".equalsIgnoreCase(locatorType)) {
            score += 4;
        }

        String tagName = normalizeForComparison(asString(node.get("tagName")));
        if (expectsPasswordField) {
            String inputType = normalizeForComparison(asString(node.get("inputType")));
            if (!"password".equals(inputType) && !hasPasswordIntent(candidateIntentTokens)) {
                return 0;
            }
            if ("password".equals(inputType)) {
                score += 20;
            }
            if (hasPasswordIntent(candidateIntentTokens)) {
                score += 20;
            }
        }

        if (expectsEmailField) {
            if (hasEmailIntent(candidateIntentTokens)) {
                score += 15;
            }
        }

        if (Set.of("input", "textarea", "select").contains(tagName)) {
            score += 6;
        }

        // Desambiguar entre varios candidatos del mismo intent (p.ej. dos campos email:
        // login vs footer/newsletter). Penaliza contexto secundario; premia el form de login.
        Set<String> contextTokens = tokenizeIdentifier(asString(node.get("context")));
        if (containsSecondaryContextToken(candidateTokens) || containsSecondaryContextToken(contextTokens)) {
            score -= SECONDARY_CONTEXT_PENALTY;
        }
        if (asBoolean(node.get("inFooter"))) {
            score -= FOOTER_PENALTY;
        }
        if ((expectsEmailField || expectsPasswordField) && containsAnyToken(contextTokens, LOGIN_CONTEXT_TOKENS)) {
            score += LOGIN_CONTEXT_BONUS;
        }

        return Math.min(score, 100);
    }

    // Penalizacion (configurable) para candidatos de contexto secundario (boletin/suscripcion),
    // que suelen ser el campo equivocado cuando hay varios del mismo intent (p.ej. dos emails).
    private static final int SECONDARY_CONTEXT_PENALTY =
            (int) resolveLongEnv("SELFHEALING_SECONDARY_CONTEXT_PENALTY", 35L, 0L, 100L);
    private static final int FOOTER_PENALTY =
            (int) resolveLongEnv("SELFHEALING_FOOTER_PENALTY", 25L, 0L, 100L);
    private static final int LOGIN_CONTEXT_BONUS =
            (int) resolveLongEnv("SELFHEALING_LOGIN_CONTEXT_BONUS", 15L, 0L, 100L);

    private static final Set<String> SECONDARY_CONTEXT_TOKENS = Set.of(
            "newsletter", "newsletters", "subscribe", "subscription",
            "suscribir", "suscripcion", "boletin", "boletines", "footer");

    private static final Set<String> LOGIN_CONTEXT_TOKENS = Set.of(
            "login", "signin", "sign", "auth", "autenticacion", "sesion", "session",
            "acceso", "acceder", "ingresar", "account", "cuenta");

    private boolean containsAnyToken(Set<String> tokens, Set<String> markers) {
        if (tokens == null || tokens.isEmpty()) {
            return false;
        }
        for (String marker : markers) {
            if (tokens.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsSecondaryContextToken(Set<String> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return false;
        }
        for (String token : SECONDARY_CONTEXT_TOKENS) {
            if (tokens.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String resolveComparableLocatorValue(ParsedLocator parsed) {
        if (parsed == null || parsed.value == null || parsed.value.isBlank()) {
            return null;
        }

        if ("xpath".equalsIgnoreCase(parsed.type)) {
            String idFromXpath = extractIdFromXpath(parsed.value);
            if (idFromXpath != null && !idFromXpath.isBlank()) {
                return idFromXpath;
            }

            String nameFromXpath = extractNameFromXpath(parsed.value);
            if (nameFromXpath != null && !nameFromXpath.isBlank()) {
                return nameFromXpath;
            }
        }

        return parsed.value;
    }

    private ParsedLocator parseLocator(String locatorAsText) {
        if (locatorAsText == null || locatorAsText.isBlank()) {
            return null;
        }

        if (locatorAsText.startsWith("By.id:")) {
            return new ParsedLocator("id", locatorAsText.replace("By.id:", "").trim());
        }
        if (locatorAsText.startsWith("By.name:")) {
            return new ParsedLocator("name", locatorAsText.replace("By.name:", "").trim());
        }
        if (locatorAsText.startsWith("By.cssSelector:")) {
            return new ParsedLocator("css", locatorAsText.replace("By.cssSelector:", "").trim());
        }
        if (locatorAsText.startsWith("By.xpath:")) {
            return new ParsedLocator("xpath", locatorAsText.replace("By.xpath:", "").trim());
        }

        int idx = locatorAsText.indexOf(":");
        if (idx > 0 && idx < locatorAsText.length() - 1) {
            String type = locatorAsText.substring(0, idx).replace("By.", "").trim().toLowerCase(Locale.ROOT);
            String value = locatorAsText.substring(idx + 1).trim();
            return new ParsedLocator(type, value);
        }

        return null;
    }

    private String extractIdFromXpath(String xpath) {
        Pattern pattern = Pattern.compile("@id=['\"]([^'\"]+)['\"]");
        Matcher matcher = pattern.matcher(xpath);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String extractNameFromXpath(String xpath) {
        Pattern pattern = Pattern.compile("@name=['\"]([^'\"]+)['\"]");
        Matcher matcher = pattern.matcher(xpath);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private List<String> buildXPathRecoveryCandidates(String xpath) {
        if (xpath == null || xpath.isBlank()) {
            return List.of();
        }

        Pattern segmentPattern = Pattern.compile("/([a-zA-Z]{2,})(\\[\\d+])");
        Matcher matcher = segmentPattern.matcher(xpath);
        Set<String> variants = new LinkedHashSet<>();

        while (matcher.find()) {
            String rawTag = matcher.group(1);
            String normalizedTag = normalizeForComparison(rawTag);
            String suggestedTag = suggestClosestHtmlTag(normalizedTag);

            if (suggestedTag == null || suggestedTag.equals(normalizedTag)) {
                continue;
            }

            String segment = "/" + rawTag + matcher.group(2);
            String suggestedSegment = "/" + suggestedTag + matcher.group(2);
            variants.add(xpath.replace(segment, suggestedSegment));
        }

        return new ArrayList<>(variants);
    }

    private String suggestClosestHtmlTag(String inputTag) {
        if (inputTag == null || inputTag.isBlank()) {
            return null;
        }

        List<String> knownTags = List.of(
                "a", "button", "div", "span", "input", "textarea", "select", "option",
                "label", "form", "ul", "li", "table", "tbody", "tr", "td", "th",
                "section", "article", "header", "footer", "nav", "main", "img");

        if (knownTags.contains(inputTag)) {
            return inputTag;
        }

        String bestTag = null;
        int bestDistance = Integer.MAX_VALUE;
        int bestPrefix = -1;
        int bestLengthDelta = Integer.MAX_VALUE;
        for (String candidate : knownTags) {
            int distance = levenshteinDistance(inputTag, candidate);
            int prefix = commonPrefixLength(inputTag, candidate);
            int lengthDelta = Math.abs(inputTag.length() - candidate.length());

            boolean isBetter = distance < bestDistance
                    || (distance == bestDistance && prefix > bestPrefix)
                    || (distance == bestDistance && prefix == bestPrefix && lengthDelta < bestLengthDelta);

            if (isBetter) {
                bestDistance = distance;
                bestTag = candidate;
                bestPrefix = prefix;
                bestLengthDelta = lengthDelta;
            }
        }

        if (bestDistance <= 1) {
            return bestTag;
        }
        return null;
    }

    private int commonPrefixLength(String left, String right) {
        if (left == null || right == null) {
            return 0;
        }
        int max = Math.min(left.length(), right.length());
        int count = 0;
        while (count < max && left.charAt(count) == right.charAt(count)) {
            count++;
        }
        return count;
    }

    private int levenshteinDistance(String left, String right) {
        if (left == null || right == null) {
            return Integer.MAX_VALUE;
        }

        int[][] dp = new int[left.length() + 1][right.length() + 1];
        for (int i = 0; i <= left.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= right.length(); j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= left.length(); i++) {
            for (int j = 1; j <= right.length(); j++) {
                int cost = left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost);
            }
        }

        return dp[left.length()][right.length()];
    }

    private String escapeCssId(String id) {
        return id.replace(".", "\\.").replace(":", "\\:");
    }

    private static final class ParsedLocator {
        private final String type;
        private final String value;

        private ParsedLocator(String type, String value) {
            this.type = type;
            this.value = value;
        }
    }

    private String resolveRemoteUrl() {
        String[] candidates = {
                "SELENIUM_REMOTE_URL",
                "SELENIUM_URL",
                "SELENIUM_GRID_URL",
                "SELENIUM_HUB_URL"
        };

        for (String key : candidates) {
            String value = System.getenv(key);
            if (value != null && !value.isBlank()) {
                return ensureWdHubSuffix(value.trim());
            }
        }

        return "http://selenium-hub:4444/wd/hub";
    }

    private String ensureWdHubSuffix(String baseUrl) {
        if (baseUrl.endsWith("/wd/hub")) {
            return baseUrl;
        }

        if (baseUrl.endsWith("/")) {
            return baseUrl + "wd/hub";
        }

        return baseUrl + "/wd/hub";
    }

    private ChromeOptions buildChromeOptions() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--lang=es");
        options.addArguments("--disable-popup-blocking");
        options.addArguments("--window-size=1920,1080");
        options.addArguments("--start-maximized");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.setCapability("browserName", "chrome");
        return options;
    }

    private FirefoxOptions buildFirefoxOptions() {
        FirefoxOptions options = new FirefoxOptions();
        options.addArguments("--width=1920");
        options.addArguments("--height=1080");
        options.addArguments("--lang=es");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.setCapability("browserName", "firefox");
        return options;
    }


    /**
     * Verifica que el título de la página contenga el texto esperado.
     */
    @Then("El titulo de la pagina debe contener {string}")
    public void verificarQueElTituloContenga(String tituloEsperado) {
        System.out.println("Verificando que el título contenga: " + tituloEsperado);
        String tituloActual = DriverManager.getDriver().getTitle();
        System.out.println("Título actual: " + tituloActual);
        Assertions.assertTrue(tituloActual.contains(tituloEsperado),
                "El título debería contener: " + tituloEsperado);
    }

    /**
     * Navega a la URL especificada (puede usarse después de haber abierto el navegador).
     */
    @When("Navego a {string}")
    public void navegoA(String url) {
        System.out.println("Navegando a: " + url);
        DriverManager.getDriver().navigate().to(url);
    }

    /**
     * Navega hacia atrás en el historial del navegador.
     */
    @When("Navego hacia atras")
    public void navegoHaciaAtras() {
        System.out.println("Navegando hacia atrás");
        DriverManager.getDriver().navigate().back();
    }

    /**
     * Navega hacia adelante en el historial del navegador.
     */
    @When("Navego hacia adelante")
    public void navegoHaciaAdelante() {
        System.out.println("Navegando hacia adelante");
        DriverManager.getDriver().navigate().forward();
    }

    /**
     * Refresca la página actual.
     */
    @When("Refresco la pagina")
    public void refrescoLaPagina() {
        System.out.println("Refrescando la página");
        DriverManager.getDriver().navigate().refresh();
    }

    /**
     * Hace clic en un elemento dado su ID.
     */
    @When("Doy click en el elemento con id {string}")
    public void doyClickEnElElementoConId(String elementId) {
        System.out.println("Haciendo clic en el elemento con ID: " + elementId);
        WebElement elemento = findElementWithHealing(By.id(elementId));
        elemento.click();
    }

    @When("Escribo {string} en el elemento con xpath {string}")
    public void escriboEnElElementoConXpath(String texto, String xpath) {
        System.out.println("Intentando escribir '" + texto + "' en: " + xpath);

        WebElement campoTexto = waitForWritableElementWithHealing(By.xpath(xpath), Duration.ofSeconds(10));
        typeIntoElement(campoTexto, texto, "xpath " + xpath);
    }

        @When("Escribo {string} en el elemento con id {string}")
        public void escriboEnElElementoConId(String texto, String elementId) {
        System.out.println("Intentando escribir '" + texto + "' en el elemento con ID: " + elementId);

        WebElement campoTexto = waitForWritableElementWithHealing(By.id(elementId), Duration.ofSeconds(10));
        typeIntoElement(campoTexto, texto, "id " + elementId);
    }

    private WebElement waitForWritableElementWithHealing(By locator, Duration timeout) {
        WebDriverWait wait = new WebDriverWait(DriverManager.getDriver(), timeout);
        wait.pollingEvery(Duration.ofMillis(500));

        return wait.until(driver -> {
            try {
                WebElement candidate = findElementWithHealing(locator);
                if (candidate == null) {
                    return null;
                }
                if (!candidate.isDisplayed() || !candidate.isEnabled()) {
                    return null;
                }
                if ("true".equalsIgnoreCase(candidate.getAttribute("readonly"))) {
                    throw new IllegalStateException("❌ El elemento es de solo lectura: " + locator);
                }
                if (!isWritableCandidateSuitable(locator, candidate)) {
                    return null;
                }
                return candidate;
            } catch (NoSuchElementException | StaleElementReferenceException ignored) {
                return null;
            }
        });
    }

    private void typeIntoElement(WebElement campoTexto, String texto, String locatorDescription) {
        ((JavascriptExecutor) DriverManager.getDriver()).executeScript("arguments[0].scrollIntoView(true);", campoTexto);

        try {
            campoTexto.clear();
        } catch (InvalidElementStateException e) {
            System.err.println("⚠️ clear() falló, usando JavaScript para limpiar...");
            ((JavascriptExecutor) DriverManager.getDriver()).executeScript("arguments[0].value = '';", campoTexto);
        }

        try {
            campoTexto.sendKeys(texto);
        } catch (InvalidElementStateException e) {
            throw new IllegalStateException("❌ No fue posible escribir en el elemento con " + locatorDescription, e);
        }
    }

    private boolean isWritableCandidateSuitable(By originalLocator, WebElement candidate) {
        String tagName = normalizeForComparison(candidate.getTagName());
        if (!Set.of("input", "textarea", "select").contains(tagName)) {
            return false;
        }

        String locatorText = originalLocator == null ? "" : originalLocator.toString();
        Set<String> expectedTokens = tokenizeIdentifier(locatorText);
        Set<String> candidateTokens = new LinkedHashSet<>();
        candidateTokens.addAll(tokenizeIdentifier(candidate.getAttribute("id")));
        candidateTokens.addAll(tokenizeIdentifier(candidate.getAttribute("name")));
        candidateTokens.addAll(tokenizeIdentifier(candidate.getAttribute("aria-label")));
        candidateTokens.addAll(tokenizeIdentifier(candidate.getAttribute("placeholder")));
        candidateTokens.addAll(tokenizeIdentifier(candidate.getAttribute("type")));

        if (hasPasswordIntent(expectedTokens)) {
            String inputType = normalizeForComparison(candidate.getAttribute("type"));
            return "password".equals(inputType)
                    || hasPasswordIntent(candidateTokens);
        }

        if (hasEmailIntent(expectedTokens)) {
            return hasEmailIntent(candidateTokens)
                    || Set.of("email", "text").contains(normalizeForComparison(candidate.getAttribute("type")));
        }

        return true;
    }

    private Set<String> collectNodeTokens(Map<String, Object> node) {
        Set<String> tokens = new LinkedHashSet<>();
        tokens.addAll(tokenizeIdentifier(asString(node.get("id"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("name"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("dataTestId"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("ariaLabel"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("placeholder"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("text"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("inputType"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("role"))));
        return tokens;
    }

    private Set<String> collectIntentNodeTokens(Map<String, Object> node) {
        // Excludes text/innerText to avoid container divs gaining intent from surrounding page content
        Set<String> tokens = new LinkedHashSet<>();
        tokens.addAll(tokenizeIdentifier(asString(node.get("id"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("name"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("dataTestId"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("ariaLabel"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("placeholder"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("inputType"))));
        tokens.addAll(tokenizeIdentifier(asString(node.get("role"))));
        return tokens;
    }

    private int tokenOverlapScore(Set<String> leftTokens, Set<String> rightTokens) {
        if (leftTokens.isEmpty() || rightTokens.isEmpty()) {
            return 0;
        }
        int score = 0;
        for (String token : leftTokens) {
            if (rightTokens.contains(token)) {
                score += 14;
            }
        }
        return Math.min(score, 42);
    }

    private int semanticAliasScore(Set<String> originalTokens, Set<String> candidateTokens) {
        if (originalTokens.isEmpty() || candidateTokens.isEmpty()) {
            return 0;
        }

        int score = 0;
        for (Set<String> group : SelfHealingAliasDictionary.getGroups()) {
            if (matchesAliasGroup(originalTokens, group) && matchesAliasGroup(candidateTokens, group)) {
                score += 24;
            }
        }
        return Math.min(score, 48);
    }

    private int commonPrefixScore(String left, String right) {
        if (left.isBlank() || right.isBlank()) {
            return 0;
        }
        int max = Math.min(left.length(), right.length());
        int count = 0;
        while (count < max && left.charAt(count) == right.charAt(count)) {
            count++;
        }
        if (count >= 6) {
            return 24;
        }
        if (count >= 4) {
            return 16;
        }
        if (count >= 2) {
            return 8;
        }
        return 0;
    }

    private Set<String> tokenizeIdentifier(String value) {
        if (value == null || value.isBlank()) {
            return Collections.emptySet();
        }
        String expanded = value
                .replaceAll("([a-z])([A-Z])", "$1 $2")
                .replaceAll("[^\\p{L}\\p{Nd}]+", " ");
        String normalized = normalizeForComparison(expanded);
        if (normalized.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(normalized.split("\\s+"))
                .filter(token -> !token.isBlank())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private boolean containsAny(Set<String> tokens, Set<String> expected) {
        for (String token : tokens) {
            if (expected.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPasswordIntent(Set<String> tokens) {
        return SelfHealingAliasDictionary.matchesGroup(tokens, "password");
    }

    private boolean hasEmailIntent(Set<String> tokens) {
        return SelfHealingAliasDictionary.matchesGroup(tokens, "email");
    }

    private boolean matchesAliasGroup(Set<String> tokens, Set<String> aliases) {
        if (tokens == null || tokens.isEmpty() || aliases == null || aliases.isEmpty()) {
            return false;
        }
        for (String token : tokens) {
            String normalizedToken = normalizeForComparison(token);
            if (normalizedToken.isBlank()) {
                continue;
            }
            for (String alias : aliases) {
                String normalizedAlias = normalizeForComparison(alias);
                if (normalizedToken.equals(normalizedAlias)) {
                    return true;
                }
                if (normalizedToken.length() >= 4 && normalizedToken.contains(normalizedAlias)) {
                    return true;
                }
                if (normalizedAlias.length() >= 4 && normalizedAlias.contains(normalizedToken)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isGenericContainerCandidate(String candidateValue, Map<String, Object> node) {
        String normalizedValue = normalizeForComparison(candidateValue);
        String nodeId = normalizeForComparison(asString(node.get("id")));
        String nodeName = normalizeForComparison(asString(node.get("name")));
        String normalizedTag = normalizeForComparison(asString(node.get("tagName")));
        Set<String> genericNames = Set.of("root", "app", "main", "layout", "container", "wrapper", "content", "page");
        if (genericNames.contains(normalizedValue) || genericNames.contains(nodeId) || genericNames.contains(nodeName)) {
            return true;
        }
        return Set.of("html", "body", "main", "section", "div").contains(normalizedTag)
                && (genericNames.contains(normalizedValue) || genericNames.contains(nodeId) || genericNames.contains(nodeName));
    }

    private String normalizeForComparison(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private String asCssIdSelector(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return "#" + escapeCssId(id.trim());
    }

    private String asNameSelector(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return "[name='" + name.trim().replace("'", "\\'") + "']";
    }

    private String asDataTestIdSelector(String dataTestId) {
        if (dataTestId == null || dataTestId.isBlank()) {
            return null;
        }
        return "[data-testid='" + dataTestId.trim().replace("'", "\\'") + "']";
    }

    private String asIdXpath(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return "//*[@id='" + id.trim().replace("'", "&apos;") + "']";
    }

    private String asNameXpath(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return "//*[@name='" + name.trim().replace("'", "&apos;") + "']";
    }

    private String asDataTestIdXpath(String dataTestId) {
        if (dataTestId == null || dataTestId.isBlank()) {
            return null;
        }
        return "//*[@data-testid='" + dataTestId.trim().replace("'", "&apos;") + "']";
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    

    /**
     * Verifica que el texto de un elemento con ID dado contenga el valor esperado.
     */
    @Then("El elemento con id {string} debe contener el texto {string}")
    public void elElementoConIdDebeContenerElTexto(String elementId, String textoEsperado) {
        System.out.println("Verificando que el elemento con ID: " + elementId +
                " contenga el texto: " + textoEsperado);
        WebElement elemento = findElementWithHealing(By.id(elementId));
        String textoActual = elemento.getText();
        Assertions.assertTrue(textoActual.contains(textoEsperado),
                "El texto del elemento debería contener: " + textoEsperado +
                        ". Texto encontrado: " + textoActual);
    }

    /**
     * Verifica que la URL actual sea la esperada.
     */
    @Then("La URL actual deberia ser {string}")
    public void laUrlActualDeberiaSer(String urlEsperada) {
        System.out.println("Verificando que la URL actual sea: " + urlEsperada);
        String urlActual = DriverManager.getDriver().getCurrentUrl();
        Assertions.assertEquals(urlEsperada, urlActual,
                "La URL actual debería ser " + urlEsperada);
    }

    /**
     * Desplaza la página hasta el final (scroll).
     */
    @When("Me desplazo al final de la pagina")
    public void meDesplazoAlFinalDeLaPagina() {
        System.out.println("Desplazándose al final de la página");
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("window.scrollTo(0, document.body.scrollHeight)");
    }

    /**
     * Acepta la alerta emergente del navegador.
     */
    @When("Acepto la alerta")
    public void aceptoLaAlerta() {
        System.out.println("Aceptando la alerta");
        Alert alerta = DriverManager.getDriver().switchTo().alert();
        alerta.accept();
    }

    /**
     * Cancela (dismiss) la alerta emergente del navegador.
     */
    @When("Cancelo la alerta")
    public void canceloLaAlerta() {
        System.out.println("Cancelando la alerta");
        Alert alerta = DriverManager.getDriver().switchTo().alert();
        alerta.dismiss();
    }

    /**
     * Verifica el texto de la alerta emergente.
     */
    @Then("El texto de la alerta deberia ser {string}")
    public void elTextoDeLaAlertaDeberiaSer(String textoEsperado) {
        System.out.println("Verificando que el texto de la alerta sea: " + textoEsperado);
        Alert alerta = DriverManager.getDriver().switchTo().alert();
        String textoActual = alerta.getText();
        Assertions.assertEquals(textoEsperado, textoActual,
                "El texto de la alerta debería ser: " + textoEsperado);
    }

    /**
     * Cierra el navegador.
     */
    @Then("Cierro el navegador")
    public void cierroElNavegador() {
        System.out.println("Cerrando el navegador");
        if (DriverManager.getDriver() != null) {
            DriverManager.getDriver().quit();
        }
    }

    /**
     * Selecciona la opción con el texto visible indicado en un elemento <select>
     * identificado por su ID.
     */
    @When("Selecciono la opcion con texto {string} en el elemento con id {string}")
    public void seleccionoLaOpcionConTextoEnElElementoConId(String textoOpcion, String selectId) {
        System.out.println("Seleccionando la opción '" + textoOpcion + "' en el select con ID: " + selectId);
        WebElement selectElement = findElementWithHealing(By.id(selectId));
        Select select = new Select(selectElement);
        select.selectByVisibleText(textoOpcion);
    }

    /**
     * Verifica que el elemento con un ID específico esté presente (exista) en el DOM.
     */
    @Then("El elemento con id {string} deberia existir")
    public void elElementoConIdDeberiaExistir(String elementId) {
        System.out.println("Verificando la existencia del elemento con ID: " + elementId);
        Assertions.assertDoesNotThrow(() -> findElementWithHealing(By.id(elementId)),
                "Se esperaba que el elemento con ID: " + elementId + " existiera, pero no se encontró.");
    }

    /**
     * Verifica que el elemento con un ID específico esté visible en la página.
     */
    @Then("El elemento con id {string} deberia estar visible")
    public void elElementoConIdDeberiaEstarVisible(String elementId) {
        System.out.println("Verificando que el elemento con ID: " + elementId + " esté visible");
        WebElement elemento = findElementWithHealing(By.id(elementId));
        Assertions.assertTrue(elemento.isDisplayed(),
                "Se esperaba que el elemento con ID: " + elementId + " estuviera visible, pero no lo está.");
    }

    /**
     * Verifica que el elemento con un ID específico NO exista en el DOM.
     */
    @Then("El elemento con id {string} no deberia existir")
    public void elElementoConIdNoDeberiaExistir(String elementId) {
        System.out.println("Verificando que el elemento con ID: " + elementId + " NO exista");
        boolean existe = true;
        try {
            findElementWithHealing(By.id(elementId));
        } catch (NoSuchElementException e) {
            existe = false;
        }
        Assertions.assertFalse(existe, "Se encontró el elemento con ID: " + elementId + ", pero no debería existir.");
    }

    /**
     * Espera implícitamente X segundos para que los elementos aparezcan (aplica a todas las búsquedas).
     */
    @Given("Configuro una espera implicita de {int} segundos")
    public void configuroUnaEsperaImplicitaDeSegundos(int segundos) {
        System.out.println("Configurando una espera implícita de " + segundos + " segundos");
        DriverManager.getDriver().manage().timeouts().implicitlyWait(Duration.ofSeconds(segundos));
    }

    /**
     * Espera explícitamente a que un elemento con ID específico sea visible, durante X segundos.
     */
    @When("Espero hasta {int} segundos a que el elemento con id {string} sea visible")
    public void esperoHastaSegundosAQueElElementoConIdSeaVisible(int segundos, String elementId) {
        System.out.println("Esperando hasta " + segundos + " segundos a que el elemento con ID: " + elementId + " sea visible");
        WebDriverWait wait = new WebDriverWait(DriverManager.getDriver(), Duration.ofSeconds(segundos));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(elementId)));
    }

    /**
     * Tomar una captura de pantalla y guardarla con un nombre específico.
     */
    @Then("Guardo una captura de pantalla con nombre {string}")
    public void guardoUnaCapturaDePantallaConNombre(String nombreArchivo) {
        System.out.println("Tomando captura de pantalla con el nombre: " + nombreArchivo);
        TakesScreenshot ts = (TakesScreenshot) DriverManager.getDriver();
        File screenshot = ts.getScreenshotAs(OutputType.FILE);
        File destino = new File("./screenshots/" + nombreArchivo + ".png");
        destino.getParentFile().mkdirs();  // Crea el directorio si no existe.
        try {
            FileUtils.copyFile(screenshot, destino);
            System.out.println("Captura de pantalla guardada en: " + destino.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("No se pudo guardar la captura de pantalla: " + e.getMessage());
        }
    }

    /**
     * Cambia al iframe con el nombre o ID especificado.
     */
    @When("Cambio al iframe con id {string}")
    public void cambioAlIframeConId(String iframeId) {
        System.out.println("Cambiando al iframe con ID/Name: " + iframeId);
        DriverManager.getDriver().switchTo().frame(iframeId);
    }

    /**
     * Regresa al contexto principal desde un iframe.
     */
    @When("Regreso al contexto principal")
    public void regresoAlContextoPrincipal() {
        System.out.println("Regresando al contexto principal (main document)");
        DriverManager.getDriver().switchTo().defaultContent();
    }

    /**
     * Cambia a la nueva pestaña/ventana que se haya abierto más recientemente.
     */
    @When("Cambio a la nueva ventana o pestana")
    public void cambioALaNuevaVentanaOPestana() {
        System.out.println("Cambiando a la nueva ventana o pestaña abierta");
        for (String handle : DriverManager.getDriver().getWindowHandles()) {
            DriverManager.getDriver().switchTo().window(handle);
        }
    }

    /**
     * Presiona la tecla "Enter" en el elemento con un ID específico.
     */
    @And("Presiono la tecla Enter en el elemento con id {string}")
    public void presionoLaTeclaEnterEnElElementoConId(String elementId) {
        System.out.println("Presionando la tecla Enter en el elemento con ID: " + elementId);
        WebElement campoTexto = findElementWithHealing(By.id(elementId));
        campoTexto.sendKeys(Keys.ENTER);
    }

    /**
     * Hace clic en un elemento dado su XPath.
     */
    @When("Doy click en el elemento con xpath {string}")
    public void doyClickEnElElementoConXpath(String xpath) {
        System.out.println("Haciendo clic en el elemento con XPath: " + xpath);
        WebElement elemento = findElementWithHealing(By.xpath(xpath));
        System.out.println("⏳ HTML actual: \n" + DriverManager.getDriver().getPageSource());
        elemento.click();
    }

    /**
     * Verifica que el texto de un elemento con XPath dado contenga el valor esperado.
     */
    @Then("El elemento con xpath {string} debe contener el texto {string}")
    public void elElementoConXpathDebeContenerElTexto(String xpath, String textoEsperado) {
        System.out.println("Verificando que el elemento con XPath: " + xpath +
                " contenga el texto: " + textoEsperado);
        WebElement elemento = findElementWithHealing(By.xpath(xpath));
        String textoActual = elemento.getText();
        Assertions.assertTrue(textoActual.contains(textoEsperado),
                "El texto del elemento debería contener: " + textoEsperado +
                        ". Texto encontrado: " + textoActual);
    }

    /**
     * Verifica que el elemento con XPath dado exista en el DOM.
     */
    @Then("El elemento con xpath {string} deberia existir")
    public void elElementoConXpathDeberiaExistir(String xpath) {
        System.out.println("Verificando la existencia del elemento con XPath: " + xpath);
        Assertions.assertDoesNotThrow(() -> findElementWithHealing(By.xpath(xpath)),
                "Se esperaba que el elemento con XPath: " + xpath + " existiera, pero no se encontró.");
    }

    /**
     * Verifica que el elemento con XPath dado NO exista en el DOM.
     */
    @Then("El elemento con xpath {string} no deberia existir")
    public void elElementoConXpathNoDeberiaExistir(String xpath) {
        System.out.println("Verificando que el elemento con XPath: " + xpath + " NO exista");
        boolean existe = true;
        try {
            findElementWithHealing(By.xpath(xpath));
        } catch (NoSuchElementException e) {
            existe = false;
        }
        Assertions.assertFalse(existe,
                "Se encontró el elemento con XPath: " + xpath + ", pero no debería existir.");
    }

    /**
     * Espera explícitamente a que un elemento con XPath sea visible, durante X segundos.
     */
    @When("Espero hasta {int} segundos a que el elemento con xpath {string} sea visible")
    public void esperoHastaSegundosAQueElElementoConXpathSeaVisible(int segundos, String xpath) {
        System.out.println("Esperando hasta " + segundos + " segundos a que el elemento con XPath: " + xpath + " sea visible");
        WebDriverWait wait = new WebDriverWait(DriverManager.getDriver(), Duration.ofSeconds(segundos));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.xpath(xpath)));
    }

    /**
     * Selecciona la opción con el texto visible indicado en un elemento <select>
     * identificado por su XPath.
     */
    @When("Selecciono la opcion con texto {string} en el elemento con xpath {string}")
    public void seleccionoLaOpcionConTextoEnElElementoConXpath(String textoOpcion, String xpath) {
        System.out.println("Seleccionando la opción '" + textoOpcion + "' en el select con XPath: " + xpath);
        WebElement selectElement = findElementWithHealing(By.xpath(xpath));
        String tagName = selectElement.getTagName();
        if ("select".equalsIgnoreCase(tagName)) {
            Select select = new Select(selectElement);
            select.selectByVisibleText(textoOpcion);
        } else if ("mat-select".equalsIgnoreCase(tagName)) {
            // Click to open the mat-select dropdown
            selectElement.click();
            // Wait for the options panel to appear and select the desired option
            WebDriverWait wait = new WebDriverWait(DriverManager.getDriver(), Duration.ofSeconds(10));
            WebElement option = wait.until(ExpectedConditions.elementToBeClickable(
                By.xpath("//mat-option//span[contains(text(),'" + textoOpcion + "')]")));
            option.click();
        } else {
            throw new UnsupportedOperationException("Elemento no soportado para selección: " + tagName);
        }
    }

    /**
     * Desplaza la página hasta el inicio.
     */
    @When("Me desplazo al inicio de la pagina")
    public void meDesplazoAlInicioDeLaPagina() {
        System.out.println("Desplazándose al inicio de la página");
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("window.scrollTo(0, 0)");
    }

    /**
     * Desplaza la página hasta que el elemento con ID sea visible en la ventana.
     */
    @When("Me desplazo hasta el elemento con id {string}")
    public void meDesplazoHastaElElementoConId(String elementId) {
        System.out.println("Desplazándose hasta el elemento con ID: " + elementId);
        WebElement elem = findElementWithHealing(By.id(elementId));
        ((JavascriptExecutor) DriverManager.getDriver()).executeScript("arguments[0].scrollIntoView(true);", elem);
    }

    /**
     * Desplaza la página hasta que el elemento con XPath sea visible en la ventana.
     */
    @When("Me desplazo hasta el elemento con xpath {string}")
    public void meDesplazoHastaElElementoConXpath(String xpath) {
        System.out.println("Desplazándose hasta el elemento con XPath: " + xpath);
        WebElement elem = findElementWithHealing(By.xpath(xpath));
        ((JavascriptExecutor) DriverManager.getDriver()).executeScript("arguments[0].scrollIntoView(true);", elem);
    }

    /**
     * Desplaza la página a coordenadas X e Y específicas.
     */
    @When("Me desplazo a las coordenadas {int}, {int}")
    public void meDesplazoALasCoordenadas(int x, int y) {
        System.out.println("Desplazándose a las coordenadas X=" + x + ", Y=" + y);
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("window.scrollTo(arguments[0], arguments[1]);", x, y);
    }

    /**
     * Ubica un elemento por XPATH y da ENTER sobre el
     */
    @And("Presiono la tecla Enter en el elemento con xpath {string}")
    public void presionoLaTeclaEnterEnElElementoConXpath(String xpath) {
        System.out.println("Presionando la tecla Enter en el elemento con XPath: " + xpath);
        WebElement elemento = findElementWithHealing(By.xpath(xpath));
        elemento.sendKeys(Keys.ENTER);
    }

    /**
     * Hace clic en un elemento (por JavaScript) dada su ID.
     */
    @When("Doy click por JavaScript en el elemento con id {string}")
    public void doyClickJsEnElementoConId(String elementId) {
        System.out.println("Haciendo clic (JS) en el elemento con ID: " + elementId);
        WebElement elemento = findElementWithHealing(By.id(elementId));
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("arguments[0].click();", elemento);
    }

    /**
     * Hace clic en un elemento (por JavaScript) dada su XPath.
     */
    @When("Doy click por JavaScript en el elemento con xpath {string}")
    public void doyClickJsEnElementoConXpath(String xpath) {
        System.out.println("Haciendo clic (JS) en el elemento con XPath: " + xpath);
        WebElement elemento = findElementWithHealing(By.xpath(xpath));
        JavascriptExecutor js = (JavascriptExecutor) DriverManager.getDriver();
        js.executeScript("arguments[0].click();", elemento);
    }

    /**
     * Abre la pantalla Maximizada.
     */
    @Given("Abro el navegador en pantalla maximizada")
    public void abroElNavegadorEnPantallaMaximizada() {
        System.out.println("Abriendo el navegador en pantalla maximizada.");
        DriverManager.getDriver().manage().window().maximize();
    }


    /**
     * Espera de forma estática X segundos (Thread.sleep) sin depender de la visibilidad de ningún elemento.
     */
    @When("Espero estaticamente {int} segundos")
    public void esperoEstaticamenteSegundos(int segundos) {
        System.out.println("Esperando de forma estática " + segundos + " segundos...");
        try {
            Thread.sleep(segundos * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("La espera fue interrumpida: " + e.getMessage());
        }
    }

    /**
     * Verifica que el texto de un elemento con XPath dado contenga parcialmente el valor esperado.
     */
    @Then("El elemento con xpath {string} debe contener parcialmente el texto {string}")
    public void elElementoConXpathDebeContenerParcialmenteElTexto(String xpath, String textoEsperado) {
        System.out.println("Verificando contenido parcial del elemento con XPath: " + xpath);
        WebElement elemento = findElementWithHealing(By.xpath(xpath));
        String textoActual = elemento.getText();
        System.out.println("Texto encontrado: " + textoActual);
        Assertions.assertTrue(textoActual.contains(textoEsperado),
            "Se esperaba que el texto del elemento contuviera: \"" + textoEsperado + "\" pero fue: \"" + textoActual + "\"");
    }


}
