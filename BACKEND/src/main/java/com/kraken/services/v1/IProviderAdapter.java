package com.kraken.services.v1;

import com.kraken.models.TestCase;

import java.util.List;

public interface IProviderAdapter {

    /**
     * Export a test case to the provider.
     * @param testCase The test case to export
     * @param credentials Provider credentials
     * @param project Base URL for the project
     * @param projectKey Project key or name
     * @param sprintOrFolder Sprint/folder/iteration destination
     * @param workItemType Type of work item to create (e.g., "Task", "Issue", "Test Case")
     *                      Defaults to "Test Case" if null
     * @return ExportResult with status and details
     */
    ExportResult export(TestCase testCase,
                        Credentials credentials,
                        String project,
                        String projectKey,
                        String sprintOrFolder,
                        String workItemType);

    boolean destinationExists(String baseUrl,
                              String projectKeyOrName,
                              String sprintOrFolder,
                              Credentials credentials);

    List<ProviderDestinationOption> listDestinations(String baseUrl,
                                                     String projectKeyOrName,
                                                     Credentials credentials,
                                                     List<String> states);
}