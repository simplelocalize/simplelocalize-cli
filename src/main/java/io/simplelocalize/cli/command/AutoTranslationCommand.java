package io.simplelocalize.cli.command;

import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.client.dto.proxy.Configuration;
import io.simplelocalize.cli.exception.ApiRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class AutoTranslationCommand implements CliCommand
{
  private static final Logger log = LoggerFactory.getLogger(AutoTranslationCommand.class);

  private final SimpleLocalizeClient client;
  private final Configuration configuration;

  public AutoTranslationCommand(SimpleLocalizeClient client, Configuration configuration)
  {
    this.configuration = configuration;
    this.client = client;
  }

  public void invoke() throws IOException, InterruptedException
  {
    List<String> languageKeys = Optional.of(configuration)
            .map(Configuration::getAutoTranslateLanguageKeys)
            .orElse(List.of());
    if (languageKeys.isEmpty())
    {
      log.info("Starting auto-translation for all languages");
    } else
    {
      log.info("Starting auto-translation for languages: {}", languageKeys);
    }
    List<String> autoTranslateOptions = Optional.of(configuration)
            .map(Configuration::getAutoTranslateOptions)
            .orElse(List.of());

    if (!autoTranslateOptions.isEmpty())
    {
      log.info("Auto-translation options: {}", autoTranslateOptions);
    }

    List<String> jobIds = client.startAutoTranslation(languageKeys, autoTranslateOptions);
    if (jobIds.isEmpty())
    {
      log.warn("No languages to auto-translate");
      return;
    }
    log.info("Auto-translation started");

    JobWaiter jobWaiter = new JobWaiter(client);
    Set<String> errors = new LinkedHashSet<>();
    int texts = 0;
    int languages = 0;
    for (String jobId : jobIds)
    {
      JobResult result = jobWaiter.waitForJob(jobId);
      if (result.error() != null)
      {
        errors.add(result.error());
      }
      if (result.changes() > 0)
      {
        texts += result.changes();
        languages++;
      }
    }
    if (texts > 0)
    {
      log.info("Auto-translated texts: {}, languages: {}", texts, languages);
    }
    if (!errors.isEmpty())
    {
      throw new ApiRequestException("Auto-translation failed: " + String.join(", ", errors));
    }
    log.info("Auto-translation finished");
  }

}
