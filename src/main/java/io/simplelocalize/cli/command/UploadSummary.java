package io.simplelocalize.cli.command;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * What the uploaded files have changed in the project. It is only shown to the user, so a response without it doesn't fail an upload.
 */
class UploadSummary
{
  private static final Logger log = LoggerFactory.getLogger(UploadSummary.class);

  private int newKeys;
  private int changedTranslations;
  private int deletedKeys;
  private int deprecatedKeys;

  void add(String response)
  {
    try
    {
      Configuration configuration = Configuration.builder().options(Option.SUPPRESS_EXCEPTIONS).build();
      DocumentContext json = JsonPath.using(configuration).parse(response);
      newKeys += read(json, "newKeys");
      changedTranslations += read(json, "changedTranslations");
      deletedKeys += read(json, "deletedKeys");
      deprecatedKeys += read(json, "deprecatedKeys");
    } catch (Exception e)
    {
      log.debug("Unable to read upload summary", e);
    }
  }

  private static int read(DocumentContext json, String field)
  {
    Integer value = json.read("$.data." + field, Integer.class);
    return value == null ? 0 : value;
  }

  /**
   * @return empty text when nothing was changed
   */
  String format()
  {
    List<String> output = new ArrayList<>();
    append(output, "new keys", newKeys);
    append(output, "new or changed translations", changedTranslations);
    append(output, "deleted keys", deletedKeys);
    append(output, "deprecated keys", deprecatedKeys);
    return String.join(", ", output);
  }

  private static void append(List<String> output, String name, int count)
  {
    if (count > 0)
    {
      output.add(name + ": " + count);
    }
  }
}
