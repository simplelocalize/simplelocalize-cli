package io.simplelocalize.cli.command;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.client.dto.proxy.Configuration;
import io.simplelocalize.cli.exception.ApiRequestException;
import io.simplelocalize.cli.exception.CheckFailedException;
import io.simplelocalize.cli.exception.ConfigurationException;
import io.simplelocalize.cli.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.*;

/**
 * Quality gate for CI pipelines, throws {@link CheckFailedException} when the project does not meet the requirements.
 */
public class CheckCommand implements CliCommand
{
  private static final Logger log = LoggerFactory.getLogger(CheckCommand.class);

  // from the least to the most severe
  private static final List<String> SEVERITIES = List.of("LOW", "MEDIUM", "HIGH");
  private static final int DEFAULT_COVERAGE = 100;
  // 30 minutes
  private static final int MAX_QUALITY_CHECK_ATTEMPTS = 360;
  private static final long QUALITY_CHECK_RETRY_MILLIS = 5_000;

  private final SimpleLocalizeClient client;
  private final Configuration configuration;

  public CheckCommand(SimpleLocalizeClient client, Configuration configuration)
  {
    this.client = client;
    this.configuration = configuration;
  }

  @Override
  public void invoke() throws IOException, InterruptedException
  {
    final Integer acceptance = configuration.getCheck().getAcceptance();
    final String quality = configuration.getCheck().getQuality();
    final boolean hasQuality = StringUtils.isNotBlank(quality);
    Integer coverage = configuration.getCheck().getCoverage();
    if (coverage == null && acceptance == null && !hasQuality)
    {
      coverage = DEFAULT_COVERAGE;
    }
    validatePercentage(coverage, "coverage");
    validatePercentage(acceptance, "acceptance");
    final List<String> failingSeverities = hasQuality ? getFailingSeverities(quality) : List.of();

    if (hasQuality)
    {
      runQualityChecks();
    }

    final DocumentContext progress = JsonPath.parse(client.fetchProjectProgress());
    final int keys = progress.read("$.data.keys", Integer.class);
    final List<LanguageProgress> languages = filterLanguages(readLanguages(progress));
    if (acceptance != null && languages.stream().allMatch(LanguageProgress::isDefault))
    {
      throw new ConfigurationException("'acceptance' does not check the default language, there are no other languages to check");
    }

    final List<String> failedChecks = new ArrayList<>();
    if (coverage != null)
    {
      final int minCoverage = coverage;
      List<String> failures = languages.stream()
              .filter(language -> isBelow(language.translated(), keys, minCoverage))
              .map(language -> formatProgress(language.key(), language.translated(), keys))
              .toList();
      report("coverage", "min. " + minCoverage + "% translated", failures, failedChecks);
    }
    if (acceptance != null)
    {
      List<String> failures = languages.stream()
              .filter(language -> !language.isDefault())
              .filter(language -> isBelow(language.reviewed(), keys, acceptance))
              .map(language -> formatProgress(language.key(), language.reviewed(), keys))
              .toList();
      report("acceptance", "min. " + acceptance + "% reviewed, without the default language", failures, failedChecks);
    }
    if (hasQuality)
    {
      List<String> failures = languages.stream()
              .map(language -> formatIssues(language, failingSeverities))
              .flatMap(Optional::stream)
              .toList();
      report("quality", "no QA issues with severity: " + String.join(", ", failingSeverities), failures, failedChecks);
    }

    if (!failedChecks.isEmpty())
    {
      throw new CheckFailedException("Failed checks: " + String.join(", ", failedChecks));
    }
    log.info("All checks passed");
  }

  private void runQualityChecks() throws IOException, InterruptedException
  {
    log.info("Running QA checks...");
    JobResult result = new JobWaiter(client).waitForJob(startQualityCheck());
    if (result.error() != null)
    {
      throw new ApiRequestException("Unable to run QA checks: " + result.error());
    }
  }

  private String startQualityCheck() throws IOException, InterruptedException
  {
    for (int attempt = 1; attempt <= MAX_QUALITY_CHECK_ATTEMPTS; attempt++)
    {
      Optional<String> jobId = client.startQualityCheck();
      if (jobId.isPresent())
      {
        return jobId.get();
      }
      if (attempt == 1)
      {
        log.info("QA checks are already running in this project, waiting for them to finish...");
      }
      Thread.sleep(QUALITY_CHECK_RETRY_MILLIS);
    }
    throw new ApiRequestException("Unable to run QA checks: other QA checks are still running in this project");
  }

  private List<LanguageProgress> readLanguages(DocumentContext progress)
  {
    List<Map<String, Object>> languages = progress.read("$.data.languages");
    return languages.stream().map(LanguageProgress::of).toList();
  }

  private List<LanguageProgress> filterLanguages(List<LanguageProgress> languages)
  {
    List<String> languageKeys = configuration.getCheck().getLanguageKeys();
    if (languageKeys == null || languageKeys.isEmpty())
    {
      return languages;
    }
    List<String> projectLanguageKeys = languages.stream().map(LanguageProgress::key).toList();
    List<String> unknownLanguageKeys = languageKeys.stream().filter(key -> !projectLanguageKeys.contains(key)).toList();
    if (!unknownLanguageKeys.isEmpty())
    {
      throw new ConfigurationException("Unknown language keys: %s, project languages: %s".formatted(unknownLanguageKeys, projectLanguageKeys));
    }
    return languages.stream().filter(language -> languageKeys.contains(language.key())).toList();
  }

  private void report(String name, String requirement, List<String> failures, List<String> failedChecks)
  {
    log.info("{} {} ({})", failures.isEmpty() ? "[PASSED]" : "[FAILED]", name, requirement);
    failures.forEach(failure -> log.info("  {}", failure));
    if (!failures.isEmpty())
    {
      failedChecks.add(name);
    }
  }

  private static void validatePercentage(Integer value, String name)
  {
    if (value != null && (value < 0 || value > 100))
    {
      throw new ConfigurationException("'%s' must be a number from 0 to 100".formatted(name));
    }
  }

  private static List<String> getFailingSeverities(String minSeverity)
  {
    int index = SEVERITIES.indexOf(minSeverity.toUpperCase(Locale.ROOT));
    if (index < 0)
    {
      throw new ConfigurationException("'quality' must be one of: " + String.join(", ", SEVERITIES));
    }
    return SEVERITIES.subList(index, SEVERITIES.size());
  }

  private static boolean isBelow(int value, int keys, int minPercentage)
  {
    return (long) value * 100 < (long) minPercentage * keys;
  }

  private static String formatProgress(String languageKey, int value, int keys)
  {
    // rounded down, so an incomplete language is never shown as 100%
    long promille = (long) value * 1000 / keys;
    return "%s: %d.%d%% (%d/%d)".formatted(languageKey, promille / 10, promille % 10, value, keys);
  }

  private static Optional<String> formatIssues(LanguageProgress language, List<String> severities)
  {
    List<String> issues = severities.stream()
            .filter(severity -> language.issues().getOrDefault(severity, 0) > 0)
            .map(severity -> severity + " " + language.issues().get(severity))
            .toList();
    return issues.isEmpty() ? Optional.empty() : Optional.of(language.key() + ": " + String.join(", ", issues));
  }

  private record LanguageProgress(String key, boolean isDefault, int translated, int reviewed, Map<String, Integer> issues)
  {
    @SuppressWarnings("unchecked")
    static LanguageProgress of(Map<String, Object> json)
    {
      return new LanguageProgress(
              (String) json.get("key"),
              (Boolean) json.get("isDefault"),
              (Integer) json.get("translated"),
              (Integer) json.get("reviewed"),
              (Map<String, Integer>) json.get("issues")
      );
    }
  }
}
