package io.simplelocalize.cli.command;

import com.jayway.jsonpath.JsonPath;
import io.simplelocalize.cli.client.SimpleLocalizeClient;
import io.simplelocalize.cli.exception.ConfigurationException;
import io.simplelocalize.cli.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class CleanupCommand implements CliCommand
{
  private static final Logger log = LoggerFactory.getLogger(CleanupCommand.class);

  private final SimpleLocalizeClient client;
  private final int deprecatedOlderThan;
  private final boolean force;

  public CleanupCommand(SimpleLocalizeClient client, int deprecatedOlderThan, boolean force)
  {
    this.client = client;
    this.deprecatedOlderThan = deprecatedOlderThan;
    this.force = force;
  }

  @Override
  public void invoke() throws IOException, InterruptedException
  {
    if (deprecatedOlderThan < 0)
    {
      throw new ConfigurationException("'deprecatedOlderThan' must be a number of days, 0 or more");
    }

    String response = force ? client.deleteDeprecatedKeys(deprecatedOlderThan) : client.fetchDeprecatedKeys(deprecatedOlderThan);
    List<Map<String, String>> keys = JsonPath.read(response, "$.data");
    if (keys.isEmpty())
    {
      log.info("No keys deprecated more than {} days ago", deprecatedOlderThan);
      return;
    }

    keys.forEach(key -> log.info("  {}", format(key)));
    if (force)
    {
      log.info("Deleted keys: {}", keys.size());
    } else
    {
      log.info("Keys to delete: {}. No changes were made, use --force to delete them", keys.size());
    }
  }

  private static String format(Map<String, String> key)
  {
    String namespace = key.get("namespace");
    String deprecatedDate = key.get("deprecatedAt").substring(0, 10);
    if (StringUtils.isBlank(namespace))
    {
      return "%s (deprecated: %s)".formatted(key.get("key"), deprecatedDate);
    }
    return "%s (namespace: %s, deprecated: %s)".formatted(key.get("key"), namespace, deprecatedDate);
  }
}
