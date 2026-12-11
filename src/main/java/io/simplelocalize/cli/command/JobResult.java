package io.simplelocalize.cli.command;

/**
 * @param error   error message, {@code null} when the job succeeded
 * @param changes number of changes made by the job, e.g. auto-translated texts
 */
record JobResult(String error, int changes)
{
}
