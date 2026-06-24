package com.kraken.reports;

import net.masterthought.cucumber.Configuration;
import net.masterthought.cucumber.ReportBuilder;

import java.io.File;
import java.util.Collections;

public class CucumberReportGenerator {
    public static void main(String[] args) {
        File reportOutputDirectory = new File("target/cucumber-reports");
        String jsonFile = "target/cucumber.json";

        if (args.length > 0) {
            jsonFile = args[0];
        }
        if (args.length > 2 && "--output-directory".equals(args[1])) {
            reportOutputDirectory = new File(args[2]);
        }

        Configuration config = new Configuration(reportOutputDirectory, "Kraken Hydra");
        ReportBuilder reportBuilder = new ReportBuilder(Collections.singletonList(jsonFile), config);
        reportBuilder.generateReports();
    }
}