package io.simplelocalize.cli.command;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import io.simplelocalize.cli.client.SimpleLocalizeClient;

import java.io.IOException;
import java.util.Set;

class JobWaiter
{
  private static final Set<String> UNFINISHED_STATUSES = Set.of("QUEUED", "RUNNING");
  private static final long POLLING_INTERVAL_MILLIS = 5_000;

  private final SimpleLocalizeClient client;

  JobWaiter(SimpleLocalizeClient client)
  {
    this.client = client;
  }

  /**
   * Blocks until the job is finished.
   *
   * @return result of the job, also of a failed one
   */
  JobResult waitForJob(String jobId) throws IOException, InterruptedException
  {
    DocumentContext job = fetchJob(jobId);
    boolean isWaiting = false;
    while (UNFINISHED_STATUSES.contains(job.read("$.data.status", String.class)))
    {
      isWaiting = true;
      // some CI servers stop builds without any output
      System.out.print(".");
      Thread.sleep(POLLING_INTERVAL_MILLIS);
      job = fetchJob(jobId);
    }
    if (isWaiting)
    {
      System.out.println();
    }
    boolean isFailed = "FAILED".equals(job.read("$.data.status", String.class));
    Integer changes = job.read("$.data.numberOfChanges", Integer.class);
    return new JobResult(isFailed ? readError(jobId, job) : null, changes == null ? 0 : changes);
  }

  private static String readError(String jobId, DocumentContext job)
  {
    String message = job.read("$.data.message", String.class);
    String details = job.read("$.data.errorDetails", String.class);
    if (message == null)
    {
      return "job " + jobId + " failed or was cancelled";
    }
    return details == null ? message : message + ": " + details;
  }

  private DocumentContext fetchJob(String jobId) throws IOException, InterruptedException
  {
    // error fields are present only in failed jobs, and the number of changes only in finished ones
    Configuration configuration = Configuration.builder().options(Option.DEFAULT_PATH_LEAF_TO_NULL).build();
    return JsonPath.using(configuration).parse(client.fetchJob(jobId));
  }
}
