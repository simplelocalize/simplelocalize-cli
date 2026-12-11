package io.simplelocalize.cli.command;

import ch.qos.logback.classic.spi.ILoggingEvent;
import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.client.dto.proxy.Configuration;
import io.simplelocalize.cli.exception.ApiRequestException;
import io.simplelocalize.cli.util.TestLogEventFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class AutoTranslationCommandTest
{
  private static final String RUNNING_JOB = """
          {"msg": "OK", "status": 200, "data": {"jobId": "job", "progress": 0.5, "status": "RUNNING"}}
          """;
  private static final String FINISHED_JOB = """
          {"msg": "OK", "status": 200, "data": {"jobId": "job", "progress": 1, "status": "SUCCESS", "numberOfChanges": 15}}
          """;
  private static final String FAILED_JOB = """
          {"msg": "OK", "status": 200, "data": {"jobId": "job", "progress": 0.5, "status": "FAILED", "message": "Plan limit reached", "errorDetails": "Upgrade your plan"}}
          """;

  @Mock
  private SimpleLocalizeClient client = new SimpleLocalizeClient("https://simplelocalize.io", "my-api-key");

  @Test
  void shouldStartAutoTranslationForAllLanguagesAndWaitForAllJobs() throws IOException, InterruptedException
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    Mockito.when(client.startAutoTranslation(List.of(), List.of())).thenReturn(List.of("job-de", "job-pl"));
    Mockito.when(client.fetchJob("job-de")).thenReturn(RUNNING_JOB.replace("RUNNING", "QUEUED"), RUNNING_JOB, FINISHED_JOB);
    Mockito.when(client.fetchJob("job-pl")).thenReturn(FINISHED_JOB);

    AutoTranslationCommand autoTranslationCommand = new AutoTranslationCommand(client, configuration);
    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(autoTranslationCommand.getClass());

    //when
    autoTranslationCommand.invoke();

    //then
    Mockito.verify(client, Mockito.times(3)).fetchJob("job-de");
    Mockito.verify(client, Mockito.times(1)).fetchJob("job-pl");
    assertThat(logEventList).extracting(ILoggingEvent::getFormattedMessage).containsExactly(
            "Starting auto-translation for all languages",
            "Auto-translation started",
            "Auto-translated texts: 30, languages: 2",
            "Auto-translation finished"
    );
  }

  @Test
  void shouldStartAutoTranslationForSelectedLanguages() throws IOException, InterruptedException
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setAutoTranslateLanguageKeys(List.of("en", "pl"));
    Mockito.when(client.startAutoTranslation(List.of("en", "pl"), List.of())).thenReturn(List.of("job-pl"));
    Mockito.when(client.fetchJob("job-pl")).thenReturn(FINISHED_JOB);

    //when
    new AutoTranslationCommand(client, configuration).invoke();

    //then
    Mockito.verify(client).startAutoTranslation(List.of("en", "pl"), List.of());
  }

  @Test
  void shouldFailAfterAllJobsAreFinishedWhenOneOfThemFailed() throws IOException, InterruptedException
  {
    //given
    Mockito.when(client.startAutoTranslation(List.of(), List.of())).thenReturn(List.of("job-de", "job-pl"));
    Mockito.when(client.fetchJob("job-de")).thenReturn(FAILED_JOB);
    Mockito.when(client.fetchJob("job-pl")).thenReturn(FINISHED_JOB);

    //when & then
    assertThatThrownBy(() -> new AutoTranslationCommand(client, Configuration.defaultConfiguration()).invoke())
            .isInstanceOf(ApiRequestException.class)
            .hasMessage("Auto-translation failed: Plan limit reached: Upgrade your plan");
    Mockito.verify(client).fetchJob("job-pl");
  }

  @Test
  void shouldNotWaitWhenNoJobsWereStarted() throws IOException, InterruptedException
  {
    //given
    Mockito.when(client.startAutoTranslation(List.of(), List.of())).thenReturn(List.of());

    //when
    new AutoTranslationCommand(client, Configuration.defaultConfiguration()).invoke();

    //then
    Mockito.verify(client, Mockito.never()).fetchJob(Mockito.any());
  }
}
