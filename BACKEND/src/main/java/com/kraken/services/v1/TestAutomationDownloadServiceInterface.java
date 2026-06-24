package com.kraken.services.v1;

import org.springframework.core.io.Resource;

public interface TestAutomationDownloadServiceInterface {

    Resource getTestAutomationAsResource(String id);

    Resource getAllTestAutomationsAsZip();
}
