package io.simplelocalize.cli;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockserver.integration.ClientAndServer;
import org.mockserver.matchers.MatchType;
import org.mockserver.matchers.Times;
import picocli.CommandLine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockserver.integration.ClientAndServer.startClientAndServer;
import static org.mockserver.model.HttpRequest.request;
import static org.mockserver.model.HttpResponse.response;
import static org.mockserver.model.JsonBody.json;

@ExtendWith(MockitoExtension.class)
class SimplelocalizeCliCommandTest
{

  private final static String MOCK_SERVER_BASE_URL = "http://localhost:1080";
  private static ClientAndServer mockServer;

  @BeforeAll
  public static void startServer()
  {
    mockServer = startClientAndServer(1080);
  }

  @AfterAll
  public static void stopServer()
  {
    mockServer.stop();
  }

  @Test
  void extract()
  {
    // given
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"extract",
            "--projectType", "yahoo/react-intl",
            "--searchDir", "./",
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void upload()
  {
    // given
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload")
                            .withQueryStringParameter("uploadFormat", "multi-language-json")
                            .withQueryStringParameter("uploadOptions", "SPLIT_BY_NAMESPACES")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ 'msg': 'OK' }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"upload",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--uploadPath", "./junit/mock-server/test.json",
            "--uploadFormat", "multi-language-json",
            "--uploadOptions", "SPLIT_BY_NAMESPACES"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void download()
  {
    // given
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/cli/v2/download")
                            .withQueryStringParameter("downloadOptions", "SPLIT_BY_NAMESPACES")
                            .withQueryStringParameter("downloadFormat", "java-properties")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ \"files\": [{\"namespace\": \"my-file\", \"url\": \"https://simplelocalize.io\"}] }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"download",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--downloadPath", "./junit/mock-server/test.json",
            "--downloadFormat", "java-properties",
            "--downloadOptions", "SPLIT_BY_NAMESPACES"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void pull() throws IOException
  {
    // given
    String path = SimplelocalizeCliCommandTest.class.getClassLoader().getResource("mock-api-responses/fetch-project-empty-hosting-resources.json").getPath();
    String content = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody(content)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"pull",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--pullPath", "./my-path",
            "--environment", "latest",
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void status() throws IOException
  {
    // given
    String path = SimplelocalizeCliCommandTest.class.getClassLoader().getResource("mock-api-responses/fetch-project-empty-hosting-resources.json").getPath();
    String content = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody(content)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"status", "--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL};
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void purge() throws IOException
  {
    // given
    String path = SimplelocalizeCliCommandTest.class.getClassLoader().getResource("mock-api-responses/fetch-project-empty-hosting-resources.json").getPath();
    String content = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody(content)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    mockServer.when(request()
                            .withMethod("DELETE")
                            .withPath("/api/v1/translations/purge")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": []
                                    }
                                    """)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"purge",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--force"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void publishLatest() throws IOException
  {
    // given
    String path = SimplelocalizeCliCommandTest.class.getClassLoader().getResource("mock-api-responses/fetch-project-empty-hosting-resources.json").getPath();
    String content = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody(content)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/api/v2/environments/_latest/publish")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{}")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"publish",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--environment", "_latest"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void publishProduction() throws IOException
  {
    // given
    String path = SimplelocalizeCliCommandTest.class.getClassLoader().getResource("mock-api-responses/fetch-project-empty-hosting-resources.json").getPath();
    String content = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody(content)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/api/v2/environments/_production/publish")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{}")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"publish",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--environment", "_production"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void startAutoTranslation()
  {
    // given
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/jobs/job-pl")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": {"jobId": "job-pl", "status": "SUCCESS"}
                                    }
                                    """)
            );
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/api/v2/jobs/auto-translate")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key")
                    ,
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": [{"jobId": "job-pl", "state": "RUNNING"}]
                                    }
                                    """)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"auto-translate",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--languageKeys", "pl,en"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void startAutoTranslationWithReplaceOutdatedAndSkipReviewed()
  {
    // given
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/jobs/job-pl")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": {"jobId": "job-pl", "status": "SUCCESS"}
                                    }
                                    """)
            );
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/api/v2/jobs/auto-translate")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key")
                            .withBody(json("{\"options\": [\"REPLACE_OUTDATED\", \"SKIP_REVIEWED\"]}", MatchType.ONLY_MATCHING_FIELDS))
                    ,
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": [{"jobId": "job-pl", "state": "RUNNING"}]
                                    }
                                    """)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );
    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"auto-translate",
            "--apiKey", "my-api-key",
            "--baseUrl", MOCK_SERVER_BASE_URL,
            "--languageKeys", "pl,en",
            "--replaceOutdated",
            "--skipReviewed"
    };
    commandLine.parseArgs(args);

    //when
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void checkShouldExitWithZeroWhenPassed()
  {
    // given
    mockProjectProgress(10);
    String[] args = {"check", "--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL};

    //when
    int execute = new CommandLine(new SimplelocalizeCliCommand()).execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void checkShouldExitWithOneWhenFailed()
  {
    // given
    mockProjectProgress(9);
    String[] args = {"check", "--coverage", "95", "--languageKeys", "pl", "--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL};

    //when
    int execute = new CommandLine(new SimplelocalizeCliCommand()).execute(args);

    //then
    assertEquals(1, execute);
  }

  @Test
  void checkShouldUseParameters()
  {
    // 90% translated, 0% reviewed, the default coverage would fail
    mockProjectProgress(9);
    assertEquals(0, execute("check", "--coverage", "90"));
    mockProjectProgress(9);
    assertEquals(1, execute("check", "--coverage", "91"));

    mockProjectProgress(9);
    assertEquals(0, execute("check", "--acceptance", "0"));
    mockProjectProgress(9);
    assertEquals(1, execute("check", "--acceptance", "1"));

    // 'de' has no translations
    String languages = """
            {"key": "pl", "isDefault": false, "translated": 10, "reviewed": 0, "issues": {}},
            {"key": "de", "isDefault": false, "translated": 0, "reviewed": 0, "issues": {}}
            """;
    mockProjectLanguages(languages);
    assertEquals(0, execute("check", "--languageKeys", "pl"));
    mockProjectLanguages(languages);
    assertEquals(1, execute("check", "--languageKeys", "pl,de"));

    mockQualityCheck();
    mockProjectProgress(9);
    assertEquals(0, execute("check", "--quality", "HIGH"));
    mockQualityCheck();
    mockProjectProgress(9);
    assertEquals(1, execute("check", "--quality", "medium"));
  }

  @Test
  void checkShouldAcceptEmptySectionInConfigurationFile(@TempDir Path directory) throws Exception
  {
    Path configurationFile = Files.writeString(directory.resolve("simplelocalize.yml"), "check:\n");
    mockProjectProgress(10);

    assertEquals(0, execute("--config", configurationFile.toString(), "check", "--languageKeys", "pl"));
  }

  @Test
  void cleanupShouldNotDeleteKeysWithoutForce()
  {
    // given
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v1/translation-keys/deprecated")
                            .withQueryStringParameter("olderThanDays", "30")
                            .withHeader("X-SimpleLocalize-Token", "cleanup-list-key"),
                    Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": [{\"key\": \"unused\", \"namespace\": \"\", \"deprecatedAt\": \"2026-01-01T10:00:00Z\"}]}"));

    //when
    int execute = new CommandLine(new SimplelocalizeCliCommand()).execute("cleanup", "--deprecatedOlderThan", "30", "--apiKey", "cleanup-list-key", "--baseUrl", MOCK_SERVER_BASE_URL);

    //then
    assertEquals(0, execute);
    assertEquals(0, mockServer.retrieveRecordedRequests(request().withMethod("DELETE").withHeader("X-SimpleLocalize-Token", "cleanup-list-key")).length);
  }

  @Test
  void cleanup()
  {
    // given
    mockServer.when(request()
                            .withMethod("DELETE")
                            .withPath("/api/v1/translation-keys/deprecated")
                            .withQueryStringParameter("olderThanDays", "30")
                            .withQueryStringParameter("source", "CLI")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {"msg": "OK", "status": 200, "data": []}
                                    """)
            );
    String[] args = {"cleanup", "--deprecatedOlderThan", "30", "--force", "--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL};

    //when
    int execute = new CommandLine(new SimplelocalizeCliCommand()).execute(args);

    //then
    assertEquals(0, execute);
  }

  @Test
  void cleanupShouldRequireNumberOfDays()
  {
    String[] args = {"cleanup", "--force", "--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL};

    assertEquals(2, new CommandLine(new SimplelocalizeCliCommand()).execute(args));
  }

  private static int execute(String... args)
  {
    List<String> allArgs = new ArrayList<>(List.of(args));
    allArgs.addAll(List.of("--apiKey", "my-api-key", "--baseUrl", MOCK_SERVER_BASE_URL));
    return new CommandLine(new SimplelocalizeCliCommand()).execute(allArgs.toArray(String[]::new));
  }

  private void mockQualityCheck()
  {
    mockServer.when(request().withMethod("POST").withPath("/api/v1/qa/validate").withHeader("X-SimpleLocalize-Token", "my-api-key"), Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"jobId\": \"qa-job\"}}"));
    mockServer.when(request().withMethod("GET").withPath("/api/v2/jobs/qa-job").withHeader("X-SimpleLocalize-Token", "my-api-key"), Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"jobId\": \"qa-job\", \"status\": \"SUCCESS\"}}"));
  }

  private void mockProjectProgress(int translated)
  {
    mockProjectLanguages("""
            {"key": "pl", "isDefault": false, "translated": %d, "reviewed": 0, "issues": {"MEDIUM": 1}}
            """.formatted(translated));
  }

  private void mockProjectLanguages(String languages)
  {
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/project/progress")
                            .withHeader("X-SimpleLocalize-Token", "my-api-key"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    {
                                      "msg": "OK",
                                      "status": 200,
                                      "data": {
                                        "keys": 10,
                                        "languages": [%s]
                                      }
                                    }
                                    """.formatted(languages))
            );
  }

  @Test
  void init()
  {
    // given
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("sample.yml"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("""
                                    # SimpleLocalize configuration file
                                    # More info: https://simplelocalize.io/docs/cli/configuration
                                    """)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    SimplelocalizeCliCommand app = new SimplelocalizeCliCommand();
    CommandLine commandLine = new CommandLine(app);
    String[] args = {"init"};
    commandLine.parseArgs(args);

    //then
    int execute = commandLine.execute(args);

    //then
    assertEquals(0, execute);
    assertTrue(Files.exists(Path.of("simplelocalize.yml")));
  }

}
