package io.simplelocalize.cli.command;

import ch.qos.logback.classic.spi.ILoggingEvent;
import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.client.dto.UploadRequest;
import io.simplelocalize.cli.client.dto.proxy.Configuration;
import io.simplelocalize.cli.client.dto.proxy.LanguageTransform;
import io.simplelocalize.cli.client.dto.proxy.Mappings;
import io.simplelocalize.cli.exception.ApiRequestException;
import io.simplelocalize.cli.exception.ConfigurationException;
import io.simplelocalize.cli.util.TestLogEventFactory;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class UploadCommandTest
{

  @Mock
  private SimpleLocalizeClient client = new SimpleLocalizeClient("https://simplelocalize.io", "my-api-key");

  private static String originalOsName;

  @BeforeEach
  void beforeAll()
  {
    originalOsName = System.getProperty("os.name");
  }

  @AfterEach
  void tearDown()
  {
    System.setProperty("os.name", originalOsName);
  }


  @Test
  public void shouldUploadTwelveFiles() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(12)).uploadFile(
            Mockito.refEq(UploadRequest.builder()
                            .withPath(Path.of("./junit/download-test/values-{lang}/strings.xml"))
                            .withFormat("android")
                            .withOptions(Collections.emptyList())
                            .withTags(List.of())
                            .build(),
                    "languageKey", "path"
            )
    );
  }

  @Test
  public void shouldFinishUploadAfterLastFileWhenNotPresentKeysAreDeleted() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
    configuration.setUploadFormat("java-properties");
    configuration.setUploadOptions(List.of("UPDATE_TRANSLATIONS", "DELETE_NOT_PRESENT_KEYS"));

    //when
    new UploadCommand(client, configuration).invoke();

    //then
    ArgumentCaptor<UploadRequest> uploadRequests = ArgumentCaptor.forClass(UploadRequest.class);
    ArgumentCaptor<String> uploadId = ArgumentCaptor.forClass(String.class);
    InOrder inOrder = Mockito.inOrder(client);
    inOrder.verify(client, times(3)).uploadFile(uploadRequests.capture());
    inOrder.verify(client).finishUpload(uploadId.capture(), Mockito.eq(3));
    Assertions.assertThat(uploadId.getValue()).isNotBlank();
    Assertions.assertThat(uploadRequests.getAllValues()).extracting(UploadRequest::uploadId).containsOnly(uploadId.getValue());
  }

  @Test
  public void shouldShowSummaryOfAllFiles() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
    configuration.setUploadFormat("java-properties");
    configuration.setUploadOptions(List.of("DEPRECATE_NOT_PRESENT_KEYS"));
    Mockito.when(client.uploadFile(any())).thenReturn(
            "{\"data\": {\"uniqueKeysProcessed\": 5, \"newKeys\": 2, \"changedTranslations\": 3, \"deletedKeys\": 0, \"deprecatedKeys\": 0}}",
            "{\"data\": {\"uniqueKeysProcessed\": 5, \"newKeys\": 0, \"changedTranslations\": 1, \"deletedKeys\": 0, \"deprecatedKeys\": 0}}",
            // an older API version
            "{\"data\": {\"uniqueKeysProcessed\": 5}}");
    Mockito.when(client.finishUpload(any(), Mockito.anyInt())).thenReturn("{\"data\": {\"newKeys\": 0, \"changedTranslations\": 0, \"deletedKeys\": 0, \"deprecatedKeys\": 12}}");
    List<ILoggingEvent> logs = TestLogEventFactory.createAndGetLogEventList(UploadCommand.class);

    //when
    new UploadCommand(client, configuration).invoke();

    //then
    Assertions.assertThat(logs).extracting(ILoggingEvent::getFormattedMessage)
            .endsWith("Summary: new keys: 2, new or changed translations: 4, deprecated keys: 12");
  }

  @Test
  public void shouldFinishUploadWithoutSkippedEmptyFiles(@TempDir Path directory) throws Exception
  {
    //given
    Files.writeString(directory.resolve("en.json"), "{}");
    Files.writeString(directory.resolve("fr.json"), "{}");
    Files.createFile(directory.resolve("de.json"));
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setUploadPath(directory + "/{lang}.json");
    configuration.setUploadFormat("single-language-json");
    configuration.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));

    //when
    new UploadCommand(client, configuration).invoke();

    //then
    Mockito.verify(client, times(2)).uploadFile(any());
    Mockito.verify(client).finishUpload(any(), Mockito.eq(2));
  }

  @Test
  public void shouldNotFinishUploadWhenAllFilesAreEmpty(@TempDir Path directory) throws Exception
  {
    //given
    Files.createFile(directory.resolve("en.json"));
    Files.createFile(directory.resolve("de.json"));
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setUploadPath(directory + "/{lang}.json");
    configuration.setUploadFormat("single-language-json");
    configuration.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));

    //when
    new UploadCommand(client, configuration).invoke();

    //then
    Mockito.verify(client, times(0)).uploadFile(any());
    Mockito.verify(client, times(0)).finishUpload(any(), Mockito.anyInt());
  }

  @Test
  public void shouldNotFinishUploadInDryRunAndPreview() throws Exception
  {
    for (boolean isDryRun : List.of(true, false))
    {
      //given
      Configuration configuration = Configuration.defaultConfiguration();
      configuration.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
      configuration.setUploadFormat("java-properties");
      configuration.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));
      configuration.setDryRun(isDryRun);
      configuration.setPreview(!isDryRun);

      //when
      new UploadCommand(client, configuration).invoke();
    }

    //then
    Mockito.verify(client, times(0)).uploadFile(any());
    Mockito.verify(client, times(0)).finishUpload(any(), Mockito.anyInt());
  }

  @Test
  public void shouldNotFinishUploadWhenOneOfFilesFailed() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
    configuration.setUploadFormat("java-properties");
    configuration.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));
    Mockito.doReturn("{}").doThrow(new ApiRequestException("Could not read data from the file")).when(client).uploadFile(any());

    //when & then
    Assertions.assertThatThrownBy(() -> new UploadCommand(client, configuration).invoke()).isInstanceOf(ApiRequestException.class);
    Mockito.verify(client, times(0)).finishUpload(any(), Mockito.anyInt());
  }

  @Test
  public void shouldNotFinishUploadWhenItIsNotNeeded() throws Exception
  {
    //given
    Configuration manyFiles = Configuration.defaultConfiguration();
    manyFiles.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
    manyFiles.setUploadFormat("java-properties");
    Configuration oneFile = Configuration.defaultConfiguration();
    oneFile.setUploadPath("./junit/lang-in-filename-suffix/messages_de.properties");
    oneFile.setUploadFormat("java-properties");
    oneFile.setUploadLanguageKey("en");
    oneFile.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));
    Configuration preview = Configuration.defaultConfiguration();
    preview.setUploadPath("./junit/lang-in-filename-suffix/messages_{lang}.properties");
    preview.setUploadFormat("java-properties");
    preview.setUploadOptions(List.of("DELETE_NOT_PRESENT_KEYS"));
    preview.setPreview(true);

    //when
    new UploadCommand(client, manyFiles).invoke();
    new UploadCommand(client, oneFile).invoke();
    new UploadCommand(client, preview).invoke();

    //then
    Mockito.verify(client, times(0)).finishUpload(any(), Mockito.anyInt());
  }

  @Test
  public void shouldUploadOneFileWithLangTemplate() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-en/strings.xml");
    configuration.setUploadLanguageKey("en");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(1)).uploadFile(
            Mockito.refEq(UploadRequest.builder()
                            .withPath(Path.of("./junit/download-test/values-en/strings.xml"))
                            .withFormat("android")
                            .withLanguageKey("en")
                            .withOptions(Collections.emptyList())
                            .withTags(List.of())
                            .build(),
                    "path"
            )
    );
  }

  @Test
  public void shouldUploadOneFileWithOnlyTranslationKeys() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-en/strings.xml");
    configuration.setUploadFormat("android");
    configuration.setUploadLanguageKey("en");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(1)).uploadFile(
            Mockito.refEq(UploadRequest.builder()
                    .withPath(Path.of("./junit/download-test/values-en/strings.xml"))
                    .withFormat("android")
                    .withLanguageKey("en")
                    .withOptions(Collections.emptyList())
                    .withTags(List.of())
                    .build()
            )
    );
  }

  @Test
  public void shouldSkipEmptyFile() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/empty-test/strings.xml");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verifyNoInteractions(client);
  }

  @Test
  public void shouldUploadOneFile() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-en/strings.xml");
    configuration.setUploadLanguageKey("en");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(1)).uploadFile(
            Mockito.refEq(UploadRequest.builder()
                            .withPath(Path.of("./junit/download-test/values-{lang}/strings.xml"))
                            .withFormat("android")
                            .withLanguageKey("en")
                            .withOptions(Collections.emptyList())
                            .withTags(List.of())
                            .build(),
                    "path"
            )
    );
  }

  @Test
  public void shouldUploadZeroFiles() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/zero-files");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verifyNoInteractions(client);
  }


  @Test
  public void shouldNotFindMatchingFilesWhenFakeWindows() throws Exception
  {
    //given
    System.setProperty("os.name", "Windows 10");
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-en/strings.xml");
    configuration.setUploadFormat("android");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(0)).uploadFile(any());
  }

  @Test
  public void shouldMapFileSystemLanguageToSimpleLocalizeLanguageKeyOnUpload() throws Exception
  {
    //given
    List<LanguageTransform> languageTransforms = List.of(
            new LanguageTransform("en_US", "en"), // SimpleLocalize key 'en_US' is stored on disk as 'en'
            new LanguageTransform("pl_PL", "pl")); // SimpleLocalize key 'pl_PL' is stored on disk as 'pl'

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("android");
    configuration.setMappings(Mappings.builder().lang(languageTransforms).build());

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    ArgumentCaptor<UploadRequest> uploadRequestCaptor = ArgumentCaptor.forClass(UploadRequest.class);
    Mockito.verify(client, times(12)).uploadFile(uploadRequestCaptor.capture());
    List<String> uploadedLanguageKeys = uploadRequestCaptor.getAllValues().stream()
            .map(UploadRequest::languageKey)
            .toList();

    Assertions.assertThat(uploadedLanguageKeys)
            .contains("en_US", "pl_PL") // mapped values
            .contains("de", "es", "fr", "it") // unmapped languages pass through unchanged
            .doesNotContain("en", "pl"); // file system names should have been mapped away
  }

  @Test
  public void shouldUseLanguageMappingReverseValueForSingleMappedFile() throws Exception
  {
    //given
    List<LanguageTransform> languageTransforms = List.of(new LanguageTransform("en_US", "en"));

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("android");
    configuration.setMappings(Mappings.builder().lang(languageTransforms).build());

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    ArgumentCaptor<UploadRequest> uploadRequestCaptor = ArgumentCaptor.forClass(UploadRequest.class);
    Mockito.verify(client, times(12)).uploadFile(uploadRequestCaptor.capture());
    UploadRequest enUsRequest = uploadRequestCaptor.getAllValues().stream()
            .filter(request -> "en_US".equals(request.languageKey()))
            .findFirst()
            .orElseThrow();
    Assertions.assertThat(enUsRequest.path().toString()).contains("values-en");
  }
  @Test
  public void shouldUseMultiLanguageFileFormatsReturnedByApi() throws Exception
  {
    //given
    // 'json' is not multi-language in the CLI's built-in list, so rejecting it proves the API list was used
    Mockito.when(client.fetchMultiLanguageFileFormats()).thenReturn(List.of("json"));

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("json");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);

    //then
    Assertions.assertThatThrownBy(uploadCommand::invoke)
            .isInstanceOf(ConfigurationException.class)
            .hasMessageContaining("multi-language file formats");
    Mockito.verify(client, times(0)).uploadFile(any());
  }

  @Test
  public void shouldAcceptFormatThatApiDoesNotReportAsMultiLanguage() throws Exception
  {
    //given
    // 'excel' is multi-language in the built-in list, but the API is the source of truth
    Mockito.when(client.fetchMultiLanguageFileFormats()).thenReturn(List.of("tsv"));

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("excel");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);
    uploadCommand.invoke();

    //then
    Mockito.verify(client, times(12)).uploadFile(any());
  }

  @Test
  public void shouldFallBackToBuiltInFormatsWhenApiRequestFails() throws Exception
  {
    //given
    Mockito.when(client.fetchMultiLanguageFileFormats()).thenThrow(new IOException("connection refused"));

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("excel");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);

    //then
    Assertions.assertThatThrownBy(uploadCommand::invoke)
            .isInstanceOf(ConfigurationException.class)
            .hasMessageContaining("multi-language file formats");
    Mockito.verify(client, times(0)).uploadFile(any());
  }

  @Test
  public void shouldFallBackToBuiltInFormatsWhenApiReturnsNothing() throws Exception
  {
    //given
    Mockito.when(client.fetchMultiLanguageFileFormats()).thenReturn(List.of());

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("project-json");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);

    //then
    Assertions.assertThatThrownBy(uploadCommand::invoke)
            .isInstanceOf(ConfigurationException.class)
            .hasMessageContaining("multi-language file formats");
    Mockito.verify(client, times(0)).uploadFile(any());
  }

  @Test
  public void shouldTreatMultiLanguageUploadOptionAsMultiLanguageWithoutCallingApi() throws Exception
  {
    //given
    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("android");
    configuration.setUploadOptions(List.of("MULTI_LANGUAGE"));

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);

    //then
    Assertions.assertThatThrownBy(uploadCommand::invoke)
            .isInstanceOf(ConfigurationException.class)
            .hasMessageContaining("multi-language file formats");
    Mockito.verify(client, times(0)).fetchMultiLanguageFileFormats();
  }

  @Test
  public void shouldUnderstandEnumNamesReturnedByOlderApiVersions() throws Exception
  {
    //given
    // API versions before the file-formats fix report enum names instead of format values
    Mockito.when(client.fetchMultiLanguageFileFormats()).thenReturn(List.of("MULTI_LANGUAGE_JSON", "LOCALIZABLE_XC_STRINGS", "EXCEL"));

    Configuration configuration = Configuration.defaultConfiguration();
    configuration.setApiKey("my-api-key");
    configuration.setUploadPath("./junit/download-test/values-{lang}/strings.xml");
    configuration.setUploadFormat("localizable-xcstrings");

    //when
    UploadCommand uploadCommand = new UploadCommand(client, configuration);

    //then
    Assertions.assertThatThrownBy(uploadCommand::invoke)
            .isInstanceOf(ConfigurationException.class)
            .hasMessageContaining("multi-language file formats");
    Mockito.verify(client, times(0)).uploadFile(any());
  }
}
