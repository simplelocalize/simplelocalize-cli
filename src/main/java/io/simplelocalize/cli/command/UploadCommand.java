package io.simplelocalize.cli.command;

import io.simplelocalize.cli.TemplateKeys;
import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.client.dto.FileToUpload;
import io.simplelocalize.cli.client.dto.UploadRequest;
import io.simplelocalize.cli.client.dto.proxy.Configuration;
import io.simplelocalize.cli.client.dto.proxy.LanguageTransform;
import io.simplelocalize.cli.configuration.ConfigurationValidatorUtil;
import io.simplelocalize.cli.exception.ConfigurationException;
import io.simplelocalize.cli.io.FileListReader;
import io.simplelocalize.cli.util.LanguageMappingUtil;
import io.simplelocalize.cli.util.StringUtils;
import io.simplelocalize.cli.util.SystemUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class UploadCommand implements CliCommand
{
  private static final Logger log = LoggerFactory.getLogger(UploadCommand.class);
  private static final Set<String> NOT_PRESENT_KEYS_OPTIONS = Set.of("DELETE_NOT_PRESENT_KEYS", "DEPRECATE_NOT_PRESENT_KEYS");
  private static final List<String> FALLBACK_MULTI_LANGUAGE_FILE_FORMATS = List.of("multi-language-json", "project-json", "excel", "csv-translations", "tsv", "localizable-xcstrings");
  private final FileListReader fileListReader = new FileListReader();
  private final SimpleLocalizeClient client;
  private final Configuration configuration;

  public UploadCommand(SimpleLocalizeClient client, Configuration configuration)
  {
    this.configuration = configuration;
    this.client = client;
  }

  public void invoke() throws IOException, InterruptedException
  {
    validateConfiguration(configuration);

    final boolean isDryRun = Boolean.TRUE.equals(configuration.getDryRun());
    if (isDryRun)
    {
      log.info("Dry run mode enabled, no files will be uploaded");
    }

    final boolean isPreviewMode = Boolean.TRUE.equals(configuration.getPreview());
    if (isPreviewMode)
    {
      log.info("Preview mode enabled");
    }

    String uploadPath = configuration.getUploadPath();
    if (SystemUtils.isWindows())
    {
      uploadPath = SystemUtils.convertToWindowsPath(uploadPath);
    }
    log.info("Path: {}", uploadPath);

    final String uploadFormat = configuration.getUploadFormat();
    log.info("File format: {}", uploadFormat);

    final String uploadLanguageKey = configuration.getUploadLanguageKey();
    final boolean hasDefinedLanguageKey = StringUtils.isNotEmpty(uploadLanguageKey);
    if (hasDefinedLanguageKey)
    {
      log.info("Language: {}", uploadLanguageKey);
    }

    final List<String> uploadTags = configuration.getUploadTags();
    if (!uploadTags.isEmpty())
    {
      log.info("Tags: {}", uploadTags);
    }

    final String uploadNamespace = configuration.getUploadNamespace();
    final boolean hasDefinedNamespace = StringUtils.isNotBlank(uploadNamespace);
    if (hasDefinedNamespace)
    {
      log.info("Namespace: {}", uploadNamespace);
    }

    final String uploadCustomerId = configuration.getUploadCustomerId();
    if (StringUtils.isNotEmpty(uploadCustomerId))
    {
      log.info("Customer ID: {}", uploadCustomerId);
    }

    final List<String> uploadOptions = configuration.getUploadOptions();
    if (!uploadOptions.isEmpty())
    {
      log.info("Options: {}", uploadOptions);
    }

    final List<LanguageTransform> languageTransforms = configuration.getMappings().getLang();
    if (!languageTransforms.isEmpty())
    {
      log.info("Language mapping: {}", languageTransforms);
    }

    final List<FileToUpload> filesToUpload = fileListReader.findFilesToUpload(uploadPath);
    if (filesToUpload.size() > 1)
    {
      log.info("Found {} files matching the upload path", filesToUpload.size());
    }

    if (filesToUpload.isEmpty())
    {
      log.warn("No files found to upload! Please check the upload path: {}", uploadPath);
      return;
    }

    // files are uploaded one by one, so keys not present in any of them are known only after the last one
    final boolean isFinishRequired = filesToUpload.size() > 1 && uploadOptions.stream().anyMatch(NOT_PRESENT_KEYS_OPTIONS::contains);
    final String uploadId = isFinishRequired ? UUID.randomUUID().toString() : null;
    int uploadedFiles = 0;
    final UploadSummary summary = new UploadSummary();

    for (FileToUpload fileToUpload : filesToUpload)
    {
      final Path path = fileToUpload.path();
      final long length = path.toFile().length();
      if (length == 0)
      {
        log.warn("Skipping empty file = {}", path);
        continue;
      }

      final String fileLanguage = fileToUpload.language();
      final String mappedFileLanguage = LanguageMappingUtil.toSimpleLocalizeLanguage(languageTransforms, fileLanguage);
      final String effectiveLanguageKey = hasDefinedLanguageKey ? uploadLanguageKey : mappedFileLanguage;

      final String fileNamespace = fileToUpload.namespace();
      final String effectiveNamespace = hasDefinedNamespace ? uploadNamespace : fileNamespace;

      final String translationKey = fileToUpload.translationKey();

      final UploadRequest uploadRequest = UploadRequest.builder()
              .withPath(path)
              .withTranslationKey(translationKey)
              .withFormat(uploadFormat)
              .withLanguageKey(effectiveLanguageKey)
              .withNamespace(effectiveNamespace)
              .withCustomerId(uploadCustomerId)
              .withOptions(uploadOptions)
              .withTags(uploadTags)
              .withUploadId(uploadId)
              .build();

      String logMessage = "";
      if (isDryRun)
      {
        logMessage += "Upload candidate {}";
      } else
      {
        logMessage += "Uploading {}";
      }

      if (StringUtils.isNotEmpty(fileLanguage))
      {
        logMessage += " (language: " + fileLanguage + ")";
      }

      if (StringUtils.isNotEmpty(fileNamespace))
      {
        logMessage += " (namespace: " + fileNamespace + ")";
      }

      if (StringUtils.isNotEmpty(translationKey))
      {
        logMessage += " (translation key: " + translationKey + ")";
      }

      log.info(logMessage, path);
      if (isDryRun)
      {
        continue;
      }

      if (isPreviewMode)
      {
        String output = client.previewFile(uploadRequest);
        log.info("{}", output);
      } else
      {
        summary.add(client.uploadFile(uploadRequest));
        uploadedFiles++;
      }
    }

    if (isPreviewMode)
    {
      log.info("Preview completed. No files were imported. To import files, run the command without --preview flag.");
      return;
    }

    if (isDryRun)
    {
      log.info("Dry run mode completed. Run the command without --dryRun flag to upload files.");
    } else
    {
      if (isFinishRequired && uploadedFiles > 0)
      {
        summary.add(client.finishUpload(uploadId, uploadedFiles));
      }
      log.info("Successfully uploaded all files");
      if (!summary.format().isEmpty())
      {
        log.info("Summary: {}", summary.format());
      }
    }
  }

  private void validateConfiguration(Configuration configuration)
  {
    ConfigurationValidatorUtil.validateIsNotEmptyOrNull(configuration.getUploadFormat(), "uploadFormat");
    final String uploadPath = configuration.getUploadPath();
    ConfigurationValidatorUtil.validateIsNotEmptyOrNull(uploadPath, "uploadPath");

    final boolean hasLanguagePlaceholder = uploadPath.contains(TemplateKeys.LANGUAGE_TEMPLATE_KEY);
    final String uploadLanguageKey = configuration.getUploadLanguageKey();
    final boolean hasUploadLanguageKey = StringUtils.isNotBlank(uploadLanguageKey);
    if (hasLanguagePlaceholder && hasUploadLanguageKey)
    {
      throw new ConfigurationException("You cannot use {lang} placeholder in uploadPath and language key parameter at the same time");
    }

    final boolean hasNamespacePlaceholder = uploadPath.contains(TemplateKeys.NAMESPACE_TEMPLATE_KEY);
    final String uploadNamespace = configuration.getUploadNamespace();
    final boolean hasUploadNamespace = StringUtils.isNotBlank(uploadNamespace);
    if (hasNamespacePlaceholder && hasUploadNamespace)
    {
      throw new ConfigurationException("You cannot use {ns} placeholder in uploadPath and namespace parameter at the same time");
    }

    if (hasLanguagePlaceholder && isMultiLanguage(configuration))
    {
      throw new ConfigurationException("You cannot use language key parameter with multi-language file formats");
    }
  }

  private boolean isMultiLanguage(Configuration configuration)
  {
    final List<String> uploadOptions = configuration.getUploadOptions();
    for (String uploadOption : uploadOptions)
    {
      if (uploadOption.equalsIgnoreCase("MULTI_LANGUAGE"))
      {
        return true;
      }
    }

    final String uploadFormat = normalizeFileFormat(configuration.getUploadFormat());
    for (String multiLanguageFileFormat : getMultiLanguageFileFormats())
    {
      if (normalizeFileFormat(multiLanguageFileFormat).equals(uploadFormat))
      {
        return true;
      }
    }
    return false;
  }

  private String normalizeFileFormat(String fileFormat)
  {
    if (fileFormat == null)
    {
      return "";
    }
    return fileFormat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  private List<String> getMultiLanguageFileFormats()
  {
    try
    {
      final List<String> fileFormats = client.fetchMultiLanguageFileFormats();
      if (fileFormats != null && !fileFormats.isEmpty())
      {
        return fileFormats;
      }
      log.warn("Could not load multi-language file formats from the API (empty response), using the list built into this CLI version");
    } catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
      logFileFormatsFallback(e);
    } catch (Exception e)
    {
      logFileFormatsFallback(e);
    }
    return FALLBACK_MULTI_LANGUAGE_FILE_FORMATS;
  }

  private void logFileFormatsFallback(Exception e)
  {
    final String reason = StringUtils.isNotEmpty(e.getMessage()) ? e.getMessage() : e.getClass().getSimpleName();
    log.warn("Could not load multi-language file formats from the API ({}), using the list built into this CLI version", reason);
  }
}
