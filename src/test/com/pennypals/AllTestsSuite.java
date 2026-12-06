package com.pennypals;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.discovery.ClassNameFilter;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.suite.api.IncludeClassNamePatterns;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Suite
@SelectPackages("com.pennypals")
@IncludeClassNamePatterns(".*Tests?")
public class AllTestsSuite {

    private static final Pattern TEST_NUMBER_PATTERN = Pattern.compile("\\b(\\d+)\\.\\s+");
    private static volatile boolean alreadyPrinted = false;

    static {
        printReportIfNeeded();
    }

    public static void main(String[] args) {
        alreadyPrinted = false;
        printReportIfNeeded();
    }

    public static synchronized void printReportIfNeeded() {
        if (alreadyPrinted) {
            return;
        }
        alreadyPrinted = true;

        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectPackage("com.pennypals"))
                .filters(
                        ClassNameFilter.includeClassNamePatterns(".*Tests?"),
                        ClassNameFilter.excludeClassNamePatterns(".*AllTestsSuite")
                )
                .build();

        Launcher launcher = LauncherFactory.create();
        TestPlan testPlan = launcher.discover(request);

        AtomicInteger total = new AtomicInteger();
        AtomicInteger passed = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger skipped = new AtomicInteger();
        List<String> lines = new ArrayList<>();

        launcher.registerTestExecutionListeners(new TestExecutionListener() {
            @Override
            public void executionSkipped(TestIdentifier testIdentifier, String reason) {
                if (testIdentifier.isTest()) {
                    total.incrementAndGet();
                    skipped.incrementAndGet();
                    lines.add(String.format("  [SKIPPED] %s%s",
                            testIdentifier.getDisplayName(),
                            (reason == null || reason.isBlank()) ? "" : " — " + reason));
                }
            }

            @Override
            public void executionFinished(TestIdentifier testIdentifier, TestExecutionResult result) {
                if (!testIdentifier.isTest()) {
                    return;
                }
                total.incrementAndGet();
                if (result.getStatus() == TestExecutionResult.Status.SUCCESSFUL) {
                    passed.incrementAndGet();
                    lines.add("  [PASSED]  " + testIdentifier.getDisplayName());
                } else if (result.getStatus() == TestExecutionResult.Status.ABORTED) {
                    skipped.incrementAndGet();
                    lines.add("  [ABORTED] " + testIdentifier.getDisplayName());
                } else {
                    failed.incrementAndGet();
                    String detail = result.getThrowable()
                            .map(t -> t.getClass().getSimpleName() + ": " + t.getMessage())
                            .orElse("FAILED");
                    lines.add("  [FAILED]  " + testIdentifier.getDisplayName() + " — " + detail);
                }
            }
        });

        launcher.execute(testPlan);

        lines.sort(Comparator
                .comparingInt(AllTestsSuite::extractTestNumber)
                .thenComparing(String::compareTo));

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        System.err.println();
        System.err.println("=================================================================");
        System.err.println("PENNY PALS TEST SUITE REPORT");
        System.err.println("Generated: " + timestamp);
        System.err.printf("Total: %d | Passed: %d | Failed: %d | Skipped: %d%n",
                total.get(), passed.get(), failed.get(), skipped.get());
        System.err.println("-----------------------------------------------------------------");
        for (String line : lines) {
            System.err.println(line);
        }
        System.err.println("=================================================================");
        System.err.println();
    }

    private static int extractTestNumber(String line) {
        Matcher matcher = TEST_NUMBER_PATTERN.matcher(line);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return Integer.MAX_VALUE;
            }
        }
        return Integer.MAX_VALUE;
    }
}