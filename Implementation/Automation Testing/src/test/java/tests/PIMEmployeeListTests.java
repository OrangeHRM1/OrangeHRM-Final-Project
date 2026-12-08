package tests;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.ITestResult;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Read-only functional tests for OrangeHRM PIM > Employee List.
 */
public class PIMEmployeeListTests {

    private static final String LOGIN_URL =
            "https://opensource-demo.orangehrmlive.com/web/index.php/auth/login";
    private static final String USERNAME = "Admin";
    private static final String PASSWORD = "admin123";
    private static final Duration WAIT_TIMEOUT = Duration.ofSeconds(30);

    private static final By EMPLOYEE_TABLE =
            By.cssSelector("div.oxd-table.orangehrm-employee-list[role='table']");
    private static final By TABLE_HEADERS =
            By.cssSelector(".oxd-table-header-cell[role='columnheader']");
    private static final By TABLE_ROWS =
            By.cssSelector(".oxd-table-body .oxd-table-row[role='row']");
    private static final By PAGINATION_PAGES =
            By.cssSelector(".oxd-pagination__ul .oxd-pagination-page-item--page");
    private static final By AUTOCOMPLETE_OPTIONS =
            By.cssSelector(".oxd-autocomplete-dropdown [role='option']");
    private static final By LOADING_SPINNER =
            By.cssSelector(".oxd-loading-spinner-container");
    private static final By RESULT_SUMMARY =
            By.cssSelector(".orangehrm-horizontal-padding span.oxd-text");
    private static final By TABLE_BODY =
            By.cssSelector(".oxd-table-body[role='rowgroup']");

    private static final List<String> EXPECTED_DATA_HEADERS = Arrays.asList(
            "Id", "First (& Middle) Name", "Last Name", "Job Title",
            "Employment Status", "Sub Unit", "Supervisor", "Actions");

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeMethod
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1440,1000", "--no-sandbox", "--disable-dev-shm-usage");
        if (Boolean.getBoolean("headless")) {
            options.addArguments("--headless=new");
        }
        String configuredBinary = System.getProperty("webdriver.chrome.binary");
        if (configuredBinary != null && !configuredBinary.trim().isEmpty()) {
            options.setBinary(configuredBinary.trim());
        }

        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, WAIT_TIMEOUT);
        // OrangeHRM re-renders lists and dropdowns constantly; a stale element during a
        // wait should simply trigger another poll instead of failing the test.
        wait.ignoring(StaleElementReferenceException.class);
        loginAndOpenEmployeeList();
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown(ITestResult result) {
        try {
            if (driver != null && result != null && !result.isSuccess()) {
                captureFailureScreenshot(result.getName());
            }
        } finally {
            if (driver != null) {
                driver.quit();
                driver = null;
            }
        }
    }

    // TC-PIM-LIST-01: Verify the Employee List route and its visible heading.
    @Test(description = "TC-PIM-LIST-01: Verify Employee List Page")
    public void verifyEmployeeListPageAndHeading() {
        Assert.assertTrue(driver.getCurrentUrl().endsWith("/pim/viewEmployeeList"),
                "PIM navigation should open the Employee List route.");
        Assert.assertTrue(wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//h5[normalize-space(.)='Employee Information']"))).isDisplayed(),
                "The Employee Information heading should be visible.");
        Assert.assertTrue(driver.findElement(By.xpath("//a[normalize-space(.)='Employee List']")).isDisplayed(),
                "The Employee List navigation item should be visible.");
    }

    // TC-PIM-LIST-02 / ORG-PIM-FR-002: Verify all seven filter labels and controls.
    @Test(description = "TC-PIM-LIST-02: Verify Search Filters")
    public void verifyAllSearchFiltersAreDisplayed() {
        assertFilterControlDisplayed("Employee Name", "input");
        assertFilterControlDisplayed("Employee Id", "input");
        assertFilterControlDisplayed("Employment Status", ".oxd-select-text");
        assertFilterControlDisplayed("Include", ".oxd-select-text");
        assertFilterControlDisplayed("Supervisor Name", "input");
        assertFilterControlDisplayed("Job Title", ".oxd-select-text");
        assertFilterControlDisplayed("Sub Unit", ".oxd-select-text");
    }

    // TC-PIM-LIST-03: Verify the Reset, Search, and Add buttons are visible.
    @Test(description = "TC-PIM-LIST-03: Verify Action Buttons")
    public void verifyActionButtonsAreVisible() {
        for (String buttonText : Arrays.asList("Reset", "Search", "Add")) {
            Assert.assertTrue(wait.until(ExpectedConditions.visibilityOfElementLocated(button(buttonText))).isDisplayed(),
                    buttonText + " button should be visible.");
        }
    }

    // TC-PIM-LIST-04 / ORG-PIM-FR-001: Verify named columns and the separate selection-checkbox column.
    @Test(description = "TC-PIM-LIST-04: Verify Employee Table Structure")
    public void verifyEmployeeTableStructure() {
        WebElement table = wait.until(ExpectedConditions.visibilityOfElementLocated(EMPLOYEE_TABLE));
        Assert.assertTrue(table.isDisplayed(), "The employee table should be displayed.");

        List<WebElement> headerCells = table.findElements(TABLE_HEADERS);
        Assert.assertEquals(headerCells.size(), EXPECTED_DATA_HEADERS.size() + 1,
                "The table should have one checkbox header plus the eight named data/action headers.");
        Assert.assertTrue(headerCells.get(0).findElement(By.cssSelector("input[type='checkbox']")).isEnabled(),
                "The first, blank header cell should contain an enabled select-all checkbox input.");
        Assert.assertTrue(headerCells.get(0).findElement(By.cssSelector(".oxd-checkbox-input")).isDisplayed(),
                "The styled select-all checkbox indicator should be visible.");
        Assert.assertEquals(normalizeWhitespace(headerCells.get(0).getText()), "",
                "The separate checkbox header should have no column label.");

        List<String> actualHeaders = new ArrayList<>();
        for (int i = 1; i < headerCells.size(); i++) {
            actualHeaders.add(normalizeWhitespace(headerCells.get(i).getText()));
        }
        Assert.assertEquals(actualHeaders, EXPECTED_DATA_HEADERS,
                "Visible table header text should match the Employee List columns.");
        Assert.assertTrue(table.findElement(TABLE_BODY).isDisplayed(),
                "The table body should be present even when there are no employee rows.");

        List<WebElement> dataRows = findRenderedDataRows();
        if (!dataRows.isEmpty()) {
            List<WebElement> cells = dataRows.get(0).findElements(By.cssSelector("[role='cell']"));
            Assert.assertEquals(cells.size(), EXPECTED_DATA_HEADERS.size() + 1,
                    "An employee row should have one selection cell plus eight data/action cells.");
            Assert.assertTrue(cells.get(0).findElement(By.cssSelector("input[type='checkbox']")).isEnabled(),
                    "The first employee cell should contain an enabled row-selection checkbox input.");
            Assert.assertTrue(cells.get(0).findElement(By.cssSelector(".oxd-checkbox-input")).isDisplayed(),
                    "The styled row-selection checkbox indicator should be visible.");
        }
        // No fixed employee count is asserted; an empty result table is valid.
    }

    // TC-PIM-LIST-05: Verify pagination when available, without assuming page count.
    @Test(description = "TC-PIM-LIST-05: Verify Pagination")
    public void verifyPaginationWhenAvailable() {
        wait.until(ExpectedConditions.visibilityOfElementLocated(EMPLOYEE_TABLE));
        List<WebElement> pages = driver.findElements(PAGINATION_PAGES);
        for (WebElement page : pages) {
            Assert.assertTrue(page.isDisplayed(), "Every available numbered page button should be visible.");
        }
        if (pages.size() > 1) {
            String firstPage = normalizeWhitespace(pages.get(0).getText());
            String secondPage = normalizeWhitespace(pages.get(1).getText());

            wait.until(ExpectedConditions.elementToBeClickable(pageButton(secondPage))).click();
            wait.until(ExpectedConditions.attributeContains(pageButton(secondPage), "class",
                    "oxd-pagination-page-item--page-selected"));
            Assert.assertEquals(selectedPageText(), secondPage,
                    "The second available page should become selected after navigation.");

            wait.until(ExpectedConditions.elementToBeClickable(pageButton(firstPage))).click();
            wait.until(ExpectedConditions.attributeContains(pageButton(firstPage), "class",
                    "oxd-pagination-page-item--page-selected"));
            Assert.assertEquals(selectedPageText(), firstPage,
                    "Navigation back to the initial page should work.");
        }
    }

    // TC-PIM-LIST-06 / ORG-PIM-FR-002: Search using an existing employee selected from autocomplete.
    @Test(description = "TC-PIM-LIST-06: Search by Employee Name")
    public void searchByEmployeeNameReturnsMatchingEmployeeOnly() {
        EmployeeRecord employee = requireExistingEmployeeFromCurrentResults();
        fillEmployeeNameAndSelect(employee);

        List<List<String>> rows = clickSearchAndWaitForResults(
                row -> employeeNameFromRow(row).equals(employee.fullName()));
        assertSearchReturnedRows(rows, "Employee Name", employee.fullName());
        for (List<String> row : rows) {
            Assert.assertEquals(employeeNameFromRow(row), employee.fullName(),
                    "Every returned row should match the selected Employee Name autocomplete value.");
        }
    }

    // TC-PIM-LIST-07 / ORG-PIM-FR-002: Search by an Employee ID read from an existing row.
    @Test(description = "TC-PIM-LIST-07: Search by Employee ID")
    public void searchByEmployeeIdReturnsMatchingEmployee() {
        EmployeeRecord employee = requireExistingEmployeeFromCurrentResults();
        fillTextFilter("Employee Id", employee.id);

        List<List<String>> rows = clickSearchAndWaitForResults(row -> cell(row, 1).equals(employee.id));
        assertSearchReturnedRows(rows, "Employee Id", employee.id);
        for (List<String> row : rows) {
            Assert.assertEquals(cell(row, 1), employee.id,
                    "Every returned row should match the selected existing Employee ID.");
        }
    }

    // TC-PIM-LIST-08 / ORG-PIM-FR-002: Filter using a non-empty status taken from existing table data.
    @Test(description = "TC-PIM-LIST-08: Search by Employment Status")
    public void searchByEmploymentStatusReturnsMatchingRecords() {
        String availableStatus = findStatusInVisibleEmployeeRows();
        if (availableStatus == null) {
            throw new SkipException("No non-empty Employment Status is present in the current results to search for.");
        }

        selectDropdownOption("Employment Status", availableStatus);
        List<List<String>> rows = clickSearchAndWaitForResults(row -> cell(row, 5).equals(availableStatus));
        assertSearchReturnedRows(rows, "Employment Status", availableStatus);
        for (List<String> row : rows) {
            Assert.assertEquals(cell(row, 5), availableStatus,
                    "Every returned employee should have the selected Employment Status.");
        }
    }

    // TC-PIM-LIST-09 / ORG-PIM-FR-002: Apply Employee Name and ID simultaneously.
    @Test(description = "TC-PIM-LIST-09: Search Using Combined Filters")
    public void searchUsingEmployeeNameAndIdTogether() {
        EmployeeRecord employee = requireExistingEmployeeFromCurrentResults();
        fillEmployeeNameAndSelect(employee);
        fillTextFilter("Employee Id", employee.id);

        List<List<String>> rows = clickSearchAndWaitForResults(row ->
                employeeNameFromRow(row).equals(employee.fullName()) && cell(row, 1).equals(employee.id));
        assertSearchReturnedRows(rows, "Employee Name + Employee Id", employee.fullName() + " / " + employee.id);
        for (List<String> row : rows) {
            Assert.assertEquals(employeeNameFromRow(row), employee.fullName(),
                    "Every result should satisfy the Employee Name filter.");
            Assert.assertEquals(cell(row, 1), employee.id,
                    "Every result should satisfy the Employee ID filter.");
        }
    }


    private void loginAndOpenEmployeeList() {
        driver.get(LOGIN_URL);
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("username"))).sendKeys(USERNAME);
        driver.findElement(By.name("password")).sendKeys(PASSWORD);
        driver.findElement(button("Login")).click();
        wait.until(ExpectedConditions.urlContains("/dashboard/index"));

        wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//a[normalize-space(.)='PIM']"))).click();
        wait.until(ExpectedConditions.urlContains("/pim/"));
        if (!driver.getCurrentUrl().endsWith("/pim/viewEmployeeList")) {
            wait.until(ExpectedConditions.elementToBeClickable(
                    By.xpath("//a[normalize-space(.)='Employee List']"))).click();
        }
        wait.until(ExpectedConditions.urlContains("/pim/viewEmployeeList"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//h5[normalize-space(.)='Employee Information']")));
        wait.until(ExpectedConditions.visibilityOfElementLocated(EMPLOYEE_TABLE));
        wait.until(d -> !isLoadingSpinnerDisplayed());
    }

    /** Waits for a labeled filter group and then for its requested control to be visible. */
    private void assertFilterControlDisplayed(String label, String selector) {
        WebElement group = wait.until(ExpectedConditions.visibilityOfElementLocated(filterGroup(label)));
        WebElement labelElement = group.findElement(By.cssSelector("label"));
        Assert.assertTrue(labelElement.isDisplayed(), label + " label should be visible.");

        WebElement control = wait.until(d -> {
            try {
                WebElement currentGroup = d.findElement(filterGroup(label));
                WebElement currentControl = currentGroup.findElement(By.cssSelector(selector));
                return currentGroup.isDisplayed() && currentControl.isDisplayed() ? currentControl : null;
            } catch (NoSuchElementException | StaleElementReferenceException ignored) {
                return null;
            }
        });
        Assert.assertTrue(control.isDisplayed(), label + " control should be visible.");
    }

    /** Finds the nearest OrangeHRM filter group containing the exact visible label. */
    private By filterGroup(String label) {
        return By.xpath("//label[normalize-space(.)=" + xpathLiteral(label)
                + "]/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' oxd-input-group ')][1]");
    }

    private By dropdownControl(String label) {
        return By.xpath("//label[normalize-space(.)=" + xpathLiteral(label)
                + "]/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' oxd-input-group ')][1]"
                + "//div[contains(concat(' ',normalize-space(@class),' '),' oxd-select-text ')]");
    }

    private By button(String text) {
        return By.xpath("//button[normalize-space(.)=" + xpathLiteral(text) + "]");
    }

    private By pageButton(String pageText) {
        return By.xpath("//button[contains(concat(' ',normalize-space(@class),' '),"
                + "' oxd-pagination-page-item--page ') and normalize-space(.)=" + xpathLiteral(pageText) + "]");
    }

    /** Locates, clears, and fills the input scoped to the requested filter label. */
    private void fillTextFilter(String label, String value) {
        By inputBy = By.xpath("//label[normalize-space(.)=" + xpathLiteral(label)
                + "]/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' oxd-input-group ')][1]//input");
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(inputBy));
        input.clear();
        input.sendKeys(value);
        wait.until(ExpectedConditions.attributeToBe(inputBy, "value", value));
    }

    private void fillEmployeeNameAndSelect(EmployeeRecord employee) {
        fillTextFilter("Employee Name", employee.firstName);
        selectAutocompleteSuggestion("Employee Name", employee.fullName());
    }

    /** Selects an exact live autocomplete result, rather than submitting free text. */
    private void selectAutocompleteSuggestion(String label, String expectedSuggestion) {
        By inputBy = By.xpath("//label[normalize-space(.)=" + xpathLiteral(label)
                + "]/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' oxd-input-group ')][1]//input");
        // The dropdown list is re-rendered while results stream in, so options can go stale
        // mid-check; the wait ignores StaleElementReferenceException and polls again.
        wait.until(d -> d.findElements(AUTOCOMPLETE_OPTIONS).stream()
                .anyMatch(option -> option.isDisplayed()
                        && normalizeWhitespace(option.getText()).equals(expectedSuggestion)));

        By suggestion = By.xpath("//div[contains(concat(' ',normalize-space(@class),' '),"
                + "' oxd-autocomplete-dropdown ')]//div[@role='option' and normalize-space(.)="
                + xpathLiteral(expectedSuggestion) + "]");
        wait.until(ExpectedConditions.elementToBeClickable(suggestion)).click();
        wait.until(d -> normalizeWhitespace(d.findElement(inputBy).getAttribute("value"))
                .equals(normalizeWhitespace(expectedSuggestion)));
    }

    private void selectDropdownOption(String label, String optionText) {
        wait.until(ExpectedConditions.elementToBeClickable(dropdownControl(label))).click();
        By option = By.xpath("//div[@role='option' and normalize-space(.)=" + xpathLiteral(optionText) + "]");
        wait.until(ExpectedConditions.elementToBeClickable(option)).click();
        wait.until(d -> selectedDropdownText(label).equals(optionText));
    }

    private String selectedDropdownText(String label) {
        WebElement control = driver.findElement(dropdownControl(label));
        return normalizeWhitespace(control.findElement(By.cssSelector(".oxd-select-text-input")).getText());
    }

    /**
     * Submits a filter and waits for the old, unfiltered rows to be replaced by
     * rows satisfying the active predicate, or for the application's zero-result
     * indicator. This avoids treating a still-visible matching old row as proof
     * that the asynchronous search has completed.
     */
    private List<List<String>> clickSearchAndWaitForResults(Predicate<List<String>> rowMatches) {
        String previousSummary = resultSummaryText();
        wait.until(ExpectedConditions.elementToBeClickable(button("Search"))).click();

        wait.until(d -> {
            if (isLoadingSpinnerDisplayed()) {
                return false;
            }
            List<List<String>> rows = readTableRows();
            if (!rows.isEmpty() && rows.stream().allMatch(rowMatches)) {
                return true;
            }
            return isZeroResultSummary(resultSummaryText(), previousSummary) || isNoRecordsMessageDisplayed();
        });
        return readTableRows();
    }

    private boolean isLoadingSpinnerDisplayed() {
        for (WebElement spinner : driver.findElements(LOADING_SPINNER)) {
            try {
                if (spinner.isDisplayed()) {
                    return true;
                }
            } catch (StaleElementReferenceException ignored) {
                // A disappearing spinner means the page is between render cycles; retry on next wait poll.
            }
        }
        return false;
    }

    private String resultSummaryText() {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                for (WebElement summary : driver.findElements(RESULT_SUMMARY)) {
                    String text = normalizeWhitespace(summary.getText());
                    if (text.matches("\\(\\d+\\) Records? Found")) {
                        return text;
                    }
                }
                return "";
            } catch (StaleElementReferenceException ignored) {
                // Re-query and try again.
            }
        }
        return "";
    }

    private boolean isZeroResultSummary(String currentSummary, String previousSummary) {
        if (currentSummary.isEmpty() || currentSummary.equals(previousSummary)) {
            return false;
        }
        Matcher matcher = Pattern.compile("\\((\\d+)\\) Records? Found").matcher(currentSummary);
        return matcher.matches() && "0".equals(matcher.group(1));
    }

    private boolean isNoRecordsMessageDisplayed() {
        try {
            for (WebElement row : driver.findElements(TABLE_ROWS)) {
                if (normalizeWhitespace(row.getText()).equals("No Records Found")) {
                    return true;
                }
            }
        } catch (StaleElementReferenceException ignored) {
            // Table is re-rendering; the next poll will check again.
        }
        return false;
    }

    private void assertSearchReturnedRows(List<List<String>> rows, String filter, String value) {
        Assert.assertFalse(rows.isEmpty(), "No employee rows were returned for " + filter + "='" + value
                + "'. Result summary: " + resultSummaryText() + ". A live-list record was used as the search target.");
    }

    /** Reads the table, retrying if OrangeHRM re-renders it mid-read. */
    private List<List<String>> readTableRows() {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return readTableRowsOnce();
            } catch (StaleElementReferenceException ignored) {
                // Table was re-rendered while reading; re-query it.
            }
        }
        return readTableRowsOnce();
    }

    private List<List<String>> readTableRowsOnce() {
        List<List<String>> rows = new ArrayList<>();
        for (WebElement row : driver.findElements(TABLE_ROWS)) {
            List<WebElement> cellElements = row.findElements(By.cssSelector("[role='cell']"));
            // Ignore an empty-state row (or non-data row); employee rows have a checkbox cell + 8 cells.
            if (cellElements.size() != EXPECTED_DATA_HEADERS.size() + 1) {
                continue;
            }
            List<String> cells = new ArrayList<>();
            for (WebElement cell : cellElements) {
                cells.add(normalizeWhitespace(cell.getText()));
            }
            rows.add(cells);
        }
        return rows;
    }

    private List<WebElement> findRenderedDataRows() {
        List<WebElement> dataRows = new ArrayList<>();
        for (WebElement row : driver.findElements(TABLE_ROWS)) {
            if (row.findElements(By.cssSelector("[role='cell']")).size() == EXPECTED_DATA_HEADERS.size() + 1) {
                dataRows.add(row);
            }
        }
        return dataRows;
    }

    private EmployeeRecord requireExistingEmployeeFromCurrentResults() {
        for (List<String> row : readTableRows()) {
            String id = cell(row, 1);
            String firstName = cell(row, 2);
            String lastName = cell(row, 3);
            if (!id.isEmpty() && isReadableNamePart(firstName) && isReadableNamePart(lastName)) {
                return new EmployeeRecord(id, firstName, lastName);
            }
        }
        throw new SkipException("No existing employee with a usable ID and autocomplete-compatible name "
                + "is present on the current results page.");
    }

    private boolean isReadableNamePart(String value) {
        return value != null && value.matches("[\\p{L}][\\p{L} .’'\\-]*");
    }

    private String findStatusInVisibleEmployeeRows() {
        for (List<String> row : readTableRows()) {
            String status = cell(row, 5);
            if (!status.isEmpty()) {
                return status;
            }
        }
        return null;
    }

    private String selectedPageText() {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                List<WebElement> selected = driver.findElements(By.cssSelector(
                        ".oxd-pagination__ul .oxd-pagination-page-item--page-selected"));
                return selected.isEmpty() ? "" : normalizeWhitespace(selected.get(0).getText());
            } catch (StaleElementReferenceException ignored) {
                // Pagination re-rendered; re-query.
            }
        }
        return "";
    }

    private String employeeNameFromRow(List<String> row) {
        return normalizeWhitespace(cell(row, 2) + " " + cell(row, 3));
    }

    private String cell(List<String> row, int index) {
        return index >= 0 && index < row.size() ? row.get(index) : "";
    }

    private String normalizeWhitespace(String value) {
        return value == null ? "" : value.replace('\u00a0', ' ').trim().replaceAll("\\s+", " ");
    }

    /** Escapes arbitrary visible text for a valid XPath 1.0 string literal. */
    private String xpathLiteral(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        if (!value.contains("\"")) {
            return "\"" + value + "\"";
        }
        StringBuilder expression = new StringBuilder("concat(");
        String[] parts = value.split("'", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                expression.append(",\"'\",");
            }
            expression.append("'").append(parts[i]).append("'");
        }
        return expression.append(')').toString();
    }

    private void captureFailureScreenshot(String testName) {
        try {
            Path screenshotDirectory = Paths.get("target", "failure-screenshots");
            Files.createDirectories(screenshotDirectory);
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path screenshot = screenshotDirectory.resolve(testName + "_" + timestamp + ".png");
            byte[] image = ((org.openqa.selenium.TakesScreenshot) driver)
                    .getScreenshotAs(org.openqa.selenium.OutputType.BYTES);
            Files.write(screenshot, image);
            System.err.println("Failure screenshot saved to: " + screenshot.toAbsolutePath());
        } catch (IOException | RuntimeException screenshotError) {
            System.err.println("Could not capture failure screenshot: " + screenshotError.getMessage());
        }
    }

    private static final class EmployeeRecord {
        private final String id;
        private final String firstName;
        private final String lastName;

        private EmployeeRecord(String id, String firstName, String lastName) {
            this.id = id;
            this.firstName = firstName;
            this.lastName = lastName;
        }

        private String fullName() {
            return (firstName + " " + lastName).trim().replaceAll("\\s+", " ");
        }
    }
}