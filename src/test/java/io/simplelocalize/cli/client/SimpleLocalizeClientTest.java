package io.simplelocalize.cli.client;

import ch.qos.logback.classic.spi.ILoggingEvent;
import io.simplelocalize.cli.client.dto.ExportRequest;
import io.simplelocalize.cli.client.dto.UploadRequest;
import io.simplelocalize.cli.client.dto.proxy.DownloadableFile;
import io.simplelocalize.cli.exception.ApiRequestException;
import io.simplelocalize.cli.util.TestLogEventFactory;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockserver.integration.ClientAndServer;
import org.mockserver.matchers.Times;
import org.mockserver.model.HttpRequest;
import org.mockserver.model.MediaType;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockserver.integration.ClientAndServer.startClientAndServer;
import static org.mockserver.model.HttpRequest.request;
import static org.mockserver.model.HttpResponse.response;


public class SimpleLocalizeClientTest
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
  void shouldUploadFileWithLanguageKey() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "81707741b64e68427e1a2c20e75095b1");
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload")
                            .withQueryStringParameter("uploadFormat", "multi-language-json")
                            .withQueryStringParameter("uploadOptions", "SPLIT_BY_NAMESPACES")
                            .withHeader("X-SimpleLocalize-Token", "81707741b64e68427e1a2c20e75095b1"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ 'msg': 'OK' }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    UploadRequest uploadRequest = UploadRequest.builder()
            .withPath(Path.of("./junit/mock-server/test.json"))
            .withLanguageKey(null)
            .withFormat("multi-language-json")
            .withOptions(List.of("SPLIT_BY_NAMESPACES"))
            .build();

    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(client.getClass());

    //when
    client.uploadFile(uploadRequest);

    //then
    logEventList.forEach(logEvent -> assertThat(logEvent.getFormattedMessage()).isEqualTo("File uploaded: test.json"));
  }

  @Test
  void shouldUploadFile() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "81707741b64e68427e1a2c20e75095b1");
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload")
                            .withQueryStringParameter("uploadFormat", "multi-language-json")
                            .withQueryStringParameter("languageKey", "en")
                            .withHeader("X-SimpleLocalize-Token", "81707741b64e68427e1a2c20e75095b1"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ 'msg': 'OK' }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    UploadRequest uploadRequest = UploadRequest.builder()
            .withPath(Path.of("./junit/mock-server/test.json"))
            .withLanguageKey("en")
            .withFormat("multi-language-json")
            .withOptions(List.of())
            .build();

    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(client.getClass());


    //when
    client.uploadFile(uploadRequest);

    //then
    logEventList.forEach(logEvent -> assertThat(logEvent.getFormattedMessage()).isEqualTo("File uploaded: test.json"));
  }

  @Test
  void shouldLogApiErrorMessageWhenUploadFileFailed() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "81707741b64e68427e1a2c20e75095b1");
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload")
                            .withQueryStringParameter("uploadFormat", "multi-language-json")
                            .withQueryStringParameter("languageKey", "en")
                            .withHeader("X-SimpleLocalize-Token", "81707741b64e68427e1a2c20e75095b1"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(500)
                            .withBody("{ 'msg': 'failure message' }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    UploadRequest uploadRequest = UploadRequest.builder()
            .withPath(Path.of("./junit/mock-server/test.json"))
            .withLanguageKey("en")
            .withFormat("multi-language-json")
            .withOptions(List.of())
            .build();

    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(client.getClass());

    //when & then
    Assertions
            .assertThatThrownBy(() -> client.uploadFile(uploadRequest))
            .isInstanceOf(ApiRequestException.class)
            .hasMessage("failure message");

    logEventList.forEach(logEvent -> assertThat(logEvent.getFormattedMessage()).isEqualTo("Request failed: failure message"));
  }

  @Test
  void shouldSendUploadIdAndFinishUpload() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "finish-upload-key");
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload")
                            .withQueryStringParameter("uploadId", "my-upload-id")
                            .withHeader("X-SimpleLocalize-Token", "finish-upload-key"),
                    Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"newKeys\": 1}}"));
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/cli/v2/upload/my-upload-id/finish")
                            .withQueryStringParameter("files", "2")
                            .withHeader("X-SimpleLocalize-Token", "finish-upload-key"),
                    Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"deletedKeys\": 3}}"));
    UploadRequest uploadRequest = UploadRequest.builder()
            .withPath(Path.of("./junit/mock-server/test.json"))
            .withFormat("multi-language-json")
            .withOptions(List.of())
            .withUploadId("my-upload-id")
            .build();

    //when & then
    assertThat(client.uploadFile(uploadRequest)).contains("newKeys");
    assertThat(client.finishUpload("my-upload-id", 2)).contains("deletedKeys");
  }

  @Test
  void shouldNotSendUploadIdWhenItIsNotSet() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "no-upload-id-key");
    mockServer.when(request().withPath("/cli/v2/upload").withHeader("X-SimpleLocalize-Token", "no-upload-id-key"), Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{}"));

    //when
    client.uploadFile(UploadRequest.builder()
            .withPath(Path.of("./junit/mock-server/test.json"))
            .withFormat("multi-language-json")
            .withOptions(List.of())
            .build());

    //then
    assertThat(List.of(mockServer.retrieveRecordedRequests(request().withHeader("X-SimpleLocalize-Token", "no-upload-id-key"))))
            .singleElement()
            .satisfies(httpRequest -> assertThat(((HttpRequest) httpRequest).getFirstQueryStringParameter("uploadId")).isEmpty());
  }

  @Test
  void shouldListAndDeleteDeprecatedKeys() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "deprecated-keys-key");
    for (String method : List.of("GET", "DELETE"))
    {
      mockServer.when(request()
                              .withMethod(method)
                              .withPath("/api/v1/translation-keys/deprecated")
                              .withQueryStringParameter("olderThanDays", "45")
                              .withHeader("X-SimpleLocalize-Token", "deprecated-keys-key"),
                      Times.exactly(1))
              .respond(response().withStatusCode(200).withBody("response of " + method));
    }

    //when & then
    assertThat(client.fetchDeprecatedKeys(45)).isEqualTo("response of GET");
    assertThat(client.deleteDeprecatedKeys(45)).isEqualTo("response of DELETE");
  }

  @Test
  void shouldStartQualityCheckWhenItIsNotRunning() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "quality-check-key");
    HttpRequest qualityCheckRequest = request()
            .withMethod("POST")
            .withPath("/api/v1/qa/validate")
            .withHeader("X-SimpleLocalize-Token", "quality-check-key");
    mockServer.when(qualityCheckRequest, Times.exactly(1))
            .respond(response().withStatusCode(409).withBody("{\"msg\": \"quality check is already running for this project\", \"code\": \"JOB_ALREADY_RUNNING\"}"));
    mockServer.when(qualityCheckRequest, Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"jobId\": \"my-job\"}}"));
    mockServer.when(qualityCheckRequest, Times.exactly(1))
            .respond(response().withStatusCode(429).withBody("{\"msg\": \"Too many checks\"}"));

    //when & then
    assertThat(client.startQualityCheck()).isEmpty();
    assertThat(client.startQualityCheck()).contains("my-job");
    Assertions.assertThatThrownBy(client::startQualityCheck).isInstanceOf(ApiRequestException.class).hasMessage("Too many checks");
  }

  @Test
  void shouldStartAutoTranslationAndReturnJobs() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "auto-translation-key");
    mockServer.when(request()
                            .withMethod("POST")
                            .withPath("/api/v2/jobs/auto-translate")
                            .withHeader("X-SimpleLocalize-Token", "auto-translation-key"),
                    Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": [{\"jobId\": \"job-de\", \"state\": \"RUNNING\"}, {\"jobId\": \"job-pl\", \"state\": \"RUNNING\"}]}"));
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v2/jobs/job-de")
                            .withHeader("X-SimpleLocalize-Token", "auto-translation-key"),
                    Times.exactly(1))
            .respond(response().withStatusCode(200).withBody("{\"data\": {\"jobId\": \"job-de\", \"status\": \"SUCCESS\"}}"));

    //when & then
    assertThat(client.startAutoTranslation(List.of(), List.of())).containsExactly("job-de", "job-pl");
    assertThat(client.fetchJob("job-de")).contains("SUCCESS");
  }

  @Test
  void shouldGetDownloadableFiles() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/cli/v2/download")
                            .withQueryStringParameter("downloadOptions", "SPLIT_BY_NAMESPACES")
                            .withQueryStringParameter("downloadFormat", "java-properties")
                            .withHeader("X-SimpleLocalize-Token", "96a7b6ca75c79d4af4dfd5db2946fdd4"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ \"files\": [{\"namespace\": \"my-file\", \"url\": \"https://simplelocalize.io\"}] }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    ExportRequest exportRequest = ExportRequest.builder()
            .withFormat("java-properties")
            .withOptions(List.of("SPLIT_BY_NAMESPACES"))
            .build();

    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(client.getClass());

    //when
    client.exportFiles(exportRequest);

    //then
    logEventList.forEach(logEvent -> assertThat(logEvent.getFormattedMessage()).isEqualTo("Downloadable files fetched: 1"));
  }

  @Test
  void shouldDownloadWithManyOptions() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/cli/v2/download")
                            .withQueryStringParameter("downloadOptions", "SPLIT_BY_NAMESPACES,USE_NESTED_JSON")
                            .withQueryStringParameter("downloadFormat", "java-properties")
                            .withHeader("X-SimpleLocalize-Token", "96a7b6ca75c79d4af4dfd5db2946fdd4"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withBody("{ \"files\": [{\"namespace\": \"my-file\", \"url\": \"https://simplelocalize.io\"}] }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    ExportRequest exportRequest = ExportRequest.builder()
            .withFormat("java-properties")
            .withOptions(List.of("SPLIT_BY_NAMESPACES", "USE_NESTED_JSON"))
            .build();

    List<ILoggingEvent> logEventList = TestLogEventFactory.createAndGetLogEventList(client.getClass());

    //when
    client.exportFiles(exportRequest);

    //then
    logEventList.forEach(logEvent -> assertThat(logEvent.getFormattedMessage()).isEqualTo("Downloadable files fetched: 1"));
  }


  @Test
  void shouldDownloadS3File() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/file"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withContentType(MediaType.APPLICATION_JSON_UTF_8)
                            .withBody("{}".getBytes(StandardCharsets.UTF_8))
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/file", "common", null, null, null, null);
    String downloadPath = "./junit/download-test/file.json";

    //when
    client.downloadFile(downloadableFile, downloadPath);

    //then
    assertThat(Path.of(downloadPath)).isRegularFile();
  }

  @Test
  void shouldDownloadAndTruncateBeforeWriting() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/file"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withContentType(MediaType.APPLICATION_JSON_UTF_8)
                            .withBody("sample".getBytes(StandardCharsets.UTF_8))
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/file", "common", null, null, null, null);
    String downloadPath = "./junit/truncate/file.json";

    //when
    client.downloadFile(downloadableFile, downloadPath);

    //then
    assertThat(Path.of(downloadPath)).hasContent("sample").isRegularFile();
  }

  @Test
  void shouldThrowApiRequestExceptionWhenDownloadFailsWithEmptyBody()
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/missing-file"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(403)
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/missing-file", "common", null, null, null, null);
    String downloadPath = "./junit/download-error/file.json";

    //when & then
    Assertions
            .assertThatThrownBy(() -> client.downloadFile(downloadableFile, downloadPath))
            .isInstanceOf(ApiRequestException.class)
            .hasMessage("Unknown error, HTTP Status: 403");

    assertThat(Path.of(downloadPath)).doesNotExist();
  }

  @Test
  void shouldThrowApiRequestExceptionWithMessageWhenDownloadFailsWithJsonBody()
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/expired-file"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(410)
                            .withContentType(MediaType.APPLICATION_JSON_UTF_8)
                            .withBody("{ \"msg\": \"link expired\" }")
                            .withDelay(TimeUnit.MILLISECONDS, 200)
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/expired-file", "common", null, null, null, null);
    String downloadPath = "./junit/download-error/expired.json";

    //when & then
    Assertions
            .assertThatThrownBy(() -> client.downloadFile(downloadableFile, downloadPath))
            .isInstanceOf(ApiRequestException.class)
            .hasMessage("link expired");

    assertThat(Path.of(downloadPath)).doesNotExist();
  }

  @Test
  void shouldRetryDownloadOnServerError() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/flaky-file"),
                    Times.exactly(2))
            .respond(
                    response()
                            .withStatusCode(500)
            );
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/flaky-file"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withContentType(MediaType.APPLICATION_JSON_UTF_8)
                            .withBody("{ \"key\": \"value\" }")
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/flaky-file", "common", null, null, null, null);
    String downloadPath = "./junit/download-retry/file.json";

    //when
    client.downloadFile(downloadableFile, downloadPath);

    //then
    assertThat(Path.of(downloadPath)).hasContent("{ \"key\": \"value\" }").isRegularFile();
  }

  @Test
  void shouldGiveUpDownloadAfterMaxRetryAttempts()
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "96a7b6ca75c79d4af4dfd5db2946fdd4");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/s3/broken-file"),
                    Times.exactly(3))
            .respond(
                    response()
                            .withStatusCode(503)
            );

    DownloadableFile downloadableFile = new DownloadableFile(MOCK_SERVER_BASE_URL + "/s3/broken-file", "common", null, null, null, null);
    String downloadPath = "./junit/download-retry/broken.json";

    //when & then
    Assertions
            .assertThatThrownBy(() -> client.downloadFile(downloadableFile, downloadPath))
            .isInstanceOf(ApiRequestException.class)
            .hasMessage("Unknown error, HTTP Status: 503");

    assertThat(Path.of(downloadPath)).doesNotExist();
  }
  @Test
  void shouldFetchMultiLanguageFileFormats() throws Exception
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "81707741b64e68427e1a2c20e75095b1");
    // Response shape of GET /api/v1/file-formats, wrapped by the API's global response wrapper
    String responseBody = """
            {
              "msg": "OK",
              "status": 200,
              "data": {
                "fileFormats": [
                  {"value": "java-properties", "multiLanguageSupport": false},
                  {"value": "csv", "multiLanguageSupport": false, "deprecated": true},
                  {"value": "excel", "multiLanguageSupport": true},
                  {"value": "multi-language-json", "multiLanguageSupport": true},
                  {"value": "ini", "multiLanguageSupport": false, "beta": true}
                ]
              }
            }
            """;
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v1/file-formats"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(200)
                            .withContentType(MediaType.APPLICATION_JSON)
                            .withBody(responseBody)
            );

    //when
    List<String> result = client.fetchMultiLanguageFileFormats();

    //then
    assertThat(result).containsExactly("excel", "multi-language-json");
  }

  @Test
  void shouldThrowWhenFetchingFileFormatsFails()
  {
    //given
    SimpleLocalizeClient client = new SimpleLocalizeClient(MOCK_SERVER_BASE_URL, "81707741b64e68427e1a2c20e75095b1");
    mockServer.when(request()
                            .withMethod("GET")
                            .withPath("/api/v1/file-formats"),
                    Times.exactly(1))
            .respond(
                    response()
                            .withStatusCode(500)
                            .withContentType(MediaType.APPLICATION_JSON)
                            .withBody("{\"msg\": \"Internal server error\"}")
            );

    //when & then
    Assertions.assertThatThrownBy(client::fetchMultiLanguageFileFormats)
            .isInstanceOf(ApiRequestException.class);
  }
}
