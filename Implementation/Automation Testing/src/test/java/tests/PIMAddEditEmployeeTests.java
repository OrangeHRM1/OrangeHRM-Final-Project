package tests;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.UUID;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * Add Employee UI automation for the OrangeHRM open-source demo.
 */
public class PIMAddEditEmployeeTests {

    private static final String ROOT_URL =
            "https://opensource-demo.orangehrmlive.com/web/index.php";
    private static final String BASE_URL = ROOT_URL + "/auth/login";
    private static final String ADD_EMPLOYEE_URL = ROOT_URL + "/pim/addEmployee";
    private static final String EMPLOYEE_LIST_URL = ROOT_URL + "/pim/viewEmployeeList";

    private static final String USERNAME = "Admin";
    private static final String PASSWORD = "admin123";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    private static final By USERNAME_INPUT = By.name("username");
    private static final By PASSWORD_INPUT = By.name("password");
    private static final By LOGIN_BUTTON = By.cssSelector("button[type='submit']");

    private static final By LOADER =
            By.cssSelector(".oxd-form-loader, .oxd-loading-spinner");

    private static final By FIRST_NAME_INPUT = By.name("firstName");
    private static final By MIDDLE_NAME_INPUT = By.name("middleName");
    private static final By LAST_NAME_INPUT = By.name("lastName");
    private static final By ADD_EMPLOYEE_SAVE_BUTTON =
            By.cssSelector("form.oxd-form button[type='submit']");

    private static final By FIRST_NAME_ERROR = fieldError("firstName");
    private static final By MIDDLE_NAME_ERROR = fieldError("middleName");
    private static final By LAST_NAME_ERROR = fieldError("lastName");

    private static final By EMPLOYEE_NAME_SEARCH = By.xpath(
            "//label[normalize-space()='Employee Name']"
                    + "/ancestor::div[contains(@class,'oxd-input-group')]//input");
    private static final By EMPLOYEE_SEARCH_BUTTON =
            By.cssSelector(".oxd-form button[type='submit']");
    private static final By AUTOCOMPLETE_OPTION =
            By.cssSelector(".oxd-autocomplete-option");
    private static final By EMPLOYEE_ROWS =
            By.cssSelector(".oxd-table-body .oxd-table-row");

    private static final By SUCCESS_TOAST = By.cssSelector(".oxd-toast--success");
    private static final By PERSONAL_DETAILS_HEADING =
            By.xpath("//h6[normalize-space()='Personal Details']");

    private final ThreadLocal<WebDriver> driverHolder = new ThreadLocal<>();
    private final ThreadLocal<WebDriverWait> waitHolder = new ThreadLocal<>();

    @BeforeMethod
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1440,1000");

        WebDriver driver = new ChromeDriver(options);
        driverHolder.set(driver);
        waitHolder.set(new WebDriverWait(driver, DEFAULT_TIMEOUT));

        driver.get(BASE_URL);
        getWait().until(ExpectedConditions.visibilityOfElementLocated(USERNAME_INPUT))
                .sendKeys(USERNAME);
        driver.findElement(PASSWORD_INPUT).sendKeys(PASSWORD);
        getWait().until(ExpectedConditions.elementToBeClickable(LOGIN_BUTTON)).click();
        getWait().until(ExpectedConditions.urlContains("/dashboard/index"));
        waitForLoaderToFinish();

        openAddEmployeePage();
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown(ITestResult result) {
        WebDriver driver = driverHolder.get();
        try {
            if (driver != null && result.getStatus() == ITestResult.FAILURE) {
                captureFailureScreenshot(driver, result.getMethod().getMethodName());
            }
        } finally {
            if (driver != null) {
                driver.quit();
            }
            waitHolder.remove();
            driverHolder.remove();
        }
    }

    @Test(description = "TC-PIM-ADD-01: Create an employee with valid data")
    public void addEmployeeWithValidDataShowsPersonalDetailsAndSuccess() {
        EmployeeData employee = uniqueEmployeeData(true);
        fillEmployeeName(employee);

        clickSave();

        // Verify success feedback and that the application opened the new record.
        WebElement toast = getWait().until(
                ExpectedConditions.visibilityOfElementLocated(SUCCESS_TOAST));
        Assert.assertTrue(toast.getText().toLowerCase().contains("successfully saved"),
                "Expected a successful-save notification, but saw: " + toast.getText());

        getWait().until(ExpectedConditions.urlContains("/pim/viewPersonalDetails/empNumber/"));
        Assert.assertTrue(getWait().until(
                        ExpectedConditions.visibilityOfElementLocated(PERSONAL_DETAILS_HEADING))
                        .isDisplayed(),
                "Personal Details page should be displayed after saving.");
        waitForLoaderToFinish();
        Assert.assertEquals(getWait().until(
                        ExpectedConditions.visibilityOfElementLocated(FIRST_NAME_INPUT))
                        .getAttribute("value"),
                employee.firstName, "The created employee's first name should be shown.");
        Assert.assertEquals(driver().findElement(LAST_NAME_INPUT).getAttribute("value"),
                employee.lastName, "The created employee's last name should be shown.");
    }

    @Test(description = "TC-PIM-ADD-02: Find the newly created employee in Employee List")
    public void newlyAddedEmployeeAppearsInEmployeeListSearch() {
        EmployeeData employee = uniqueEmployeeData(false);
        fillEmployeeName(employee);
        clickSave();

        getWait().until(ExpectedConditions.urlContains("/pim/viewPersonalDetails/empNumber/"));
        openEmployeeListPage();

        WebElement nameSearch = getWait().until(
                ExpectedConditions.visibilityOfElementLocated(EMPLOYEE_NAME_SEARCH));
        nameSearch.sendKeys(employee.firstName + " " + employee.lastName);

        // OrangeHRM's Employee Name search is an autocomplete; select its result
        // before submitting the search form.
        getWait().until(ExpectedConditions.visibilityOfElementLocated(AUTOCOMPLETE_OPTION)).click();
        getWait().until(ExpectedConditions.elementToBeClickable(EMPLOYEE_SEARCH_BUTTON)).click();

        waitForLoaderToFinish();

        // The results table is re-rendered after a search, so rows can go stale
        // while we poll. Ignore stale references and simply poll again.
        boolean employeeFound;
        try {
            employeeFound = getWait()
                    .ignoring(StaleElementReferenceException.class)
                    .until(d -> {
                        for (WebElement row : d.findElements(EMPLOYEE_ROWS)) {
                            String rowText = row.getText();
                            if (rowText.contains(employee.firstName)
                                    && rowText.contains(employee.lastName)) {
                                return true;
                            }
                        }
                        return false;
                    });
        } catch (TimeoutException e) {
            employeeFound = false;
        }

        Assert.assertTrue(employeeFound,
                "Newly created employee should appear in Employee List results: "
                        + employee.firstName + " " + employee.lastName);
    }

    @Test(description = "TC-PIM-ADD-03: First Name is required")
    public void firstNameIsRequired() {
        driver().findElement(LAST_NAME_INPUT).sendKeys("RequiredCheck");
        clickSaveAndAssertRequired(FIRST_NAME_ERROR, "First Name");
    }

    @Test(description = "TC-PIM-ADD-04: Last Name is required")
    public void lastNameIsRequired() {
        driver().findElement(FIRST_NAME_INPUT).sendKeys("RequiredCheck");
        clickSaveAndAssertRequired(LAST_NAME_ERROR, "Last Name");
    }

    @Test(description = "TC-PIM-ADD-05: First Name and Last Name are both required")
    public void bothRequiredNameFieldsAreValidatedWhenEmpty() {
        clickSave();
        assertRequiredMessage(FIRST_NAME_ERROR, "First Name");
        assertRequiredMessage(LAST_NAME_ERROR, "Last Name");
        Assert.assertTrue(driver().getCurrentUrl().contains("/pim/addEmployee"),
                "The form should remain open and no employee should be created.");
    }

    @Test(description = "TC-PIM-ADD-06: First Name accepts exactly 30 characters")
    public void firstNameAcceptsMaximumLengthOfThirtyCharacters() {
        String firstName = repeat('A', 30);
        driver().findElement(FIRST_NAME_INPUT).sendKeys(firstName);
        driver().findElement(LAST_NAME_INPUT).sendKeys("BoundaryCheck");

        Assert.assertEquals(driver().findElement(FIRST_NAME_INPUT)
                        .getAttribute("value").length(),
                30, "First Name should retain all 30 entered characters.");
        getWait().until(ExpectedConditions.invisibilityOfElementLocated(FIRST_NAME_ERROR));
    }

    @Test(description = "TC-PIM-ADD-07: First Name exceeding 30 characters is rejected")
    public void firstNameExceedingMaximumLengthShowsValidation() {
        driver().findElement(FIRST_NAME_INPUT).sendKeys(repeat('A', 31));
        driver().findElement(LAST_NAME_INPUT).sendKeys("BoundaryCheck");
        assertMaximumLengthMessage(FIRST_NAME_ERROR, "First Name");
        Assert.assertEquals(driver().findElement(FIRST_NAME_INPUT)
                        .getAttribute("value").length(),
                31, "The live application validates the 31-character entry with a message.");
    }

    @Test(description = "TC-PIM-ADD-08: Middle Name exceeding 30 characters is rejected")
    public void middleNameExceedingMaximumLengthShowsValidation() {
        driver().findElement(MIDDLE_NAME_INPUT).sendKeys(repeat('B', 31));
        assertMaximumLengthMessage(MIDDLE_NAME_ERROR, "Middle Name");
    }

    @Test(description = "TC-PIM-ADD-09: Last Name exceeding 30 characters is rejected")
    public void lastNameExceedingMaximumLengthShowsValidation() {
        driver().findElement(LAST_NAME_INPUT).sendKeys(repeat('C', 31));
        assertMaximumLengthMessage(LAST_NAME_ERROR, "Last Name");
    }

    /**
     * Opens the Add Employee page by direct URL (more reliable than clicking through
     * the menu on the slow public demo), with a single retry.
     */
    private void openAddEmployeePage() {
        try {
            loadAddEmployeePage();
        } catch (TimeoutException firstAttempt) {
            loadAddEmployeePage();
        }
    }

    private void loadAddEmployeePage() {
        driver().get(ADD_EMPLOYEE_URL);
        getWait().until(ExpectedConditions.urlContains("/pim/addEmployee"));
        waitForLoaderToFinish();
        getWait().until(ExpectedConditions.visibilityOfElementLocated(FIRST_NAME_INPUT));
    }

    /** Opens the Employee List page directly. */
    private void openEmployeeListPage() {
        driver().get(EMPLOYEE_LIST_URL);
        getWait().until(ExpectedConditions.urlContains("/pim/viewEmployeeList"));
        waitForLoaderToFinish();
        getWait().until(ExpectedConditions.visibilityOfElementLocated(EMPLOYEE_NAME_SEARCH));
    }

    /** Waits until OrangeHRM's loading spinner (if any) is gone. */
    private void waitForLoaderToFinish() {
        getWait().until(ExpectedConditions.invisibilityOfElementLocated(LOADER));
    }

    private void clickSave() {
        waitForLoaderToFinish();
        getWait().until(ExpectedConditions.elementToBeClickable(ADD_EMPLOYEE_SAVE_BUTTON)).click();
    }

    private void fillEmployeeName(EmployeeData employee) {
        if (employee.firstName != null && !employee.firstName.isEmpty()) {
            driver().findElement(FIRST_NAME_INPUT).sendKeys(employee.firstName);
        }
        if (employee.middleName != null && !employee.middleName.isEmpty()) {
            driver().findElement(MIDDLE_NAME_INPUT).sendKeys(employee.middleName);
        }
        driver().findElement(LAST_NAME_INPUT).sendKeys(employee.lastName);
    }

    private void clickSaveAndAssertRequired(By errorLocator, String fieldName) {
        clickSave();
        assertRequiredMessage(errorLocator, fieldName);
        Assert.assertTrue(driver().getCurrentUrl().contains("/pim/addEmployee"),
                "The Add Employee form should remain open after required-field validation.");
    }

    private void assertRequiredMessage(By errorLocator, String fieldName) {
        String actual = getWait().until(ExpectedConditions.visibilityOfElementLocated(errorLocator))
                .getText().trim();
        Assert.assertEquals(actual, "Required",
                fieldName + " should display the required-field validation message.");
    }

    private void assertMaximumLengthMessage(By errorLocator, String fieldName) {
        String actual = getWait().until(ExpectedConditions.visibilityOfElementLocated(errorLocator))
                .getText().trim();
        Assert.assertEquals(actual, "Should not exceed 30 characters",
                fieldName + " should display the live 30-character validation message.");
    }

    private static By fieldError(String inputName) {
        return By.xpath("//input[@name='" + inputName + "']"
                + "/ancestor::div[contains(@class,'oxd-input-group')]"
                + "//span[contains(@class,'oxd-input-field-error-message')]");
    }

    private EmployeeData uniqueEmployeeData(boolean includeMiddleName) {
        String token = UUID.randomUUID().toString().replace("-", "");
        String firstName = "Auto" + token.substring(0, 12);
        String middleName = includeMiddleName ? "QA" + token.substring(12, 20) : "";
        String lastName = "User" + token.substring(20, 32);
        return new EmployeeData(firstName, middleName, lastName);
    }

    private static String repeat(char character, int count) {
        StringBuilder value = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            value.append(character);
        }
        return value.toString();
    }

    private WebDriver driver() {
        return driverHolder.get();
    }

    private WebDriverWait getWait() {
        return waitHolder.get();
    }

    private void captureFailureScreenshot(WebDriver driver, String testName) {
        try {
            Path screenshotDirectory = Paths.get("target", "screenshots");
            Files.createDirectories(screenshotDirectory);
            String filename = testName + "-" + System.currentTimeMillis() + ".png";
            File screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
            Files.copy(screenshot.toPath(), screenshotDirectory.resolve(filename));
        } catch (IOException | RuntimeException screenshotError) {
            System.err.println("Could not capture failure screenshot: "
                    + screenshotError.getMessage());
        }
    }

    private static final class EmployeeData {
        private final String firstName;
        private final String middleName;
        private final String lastName;

        private EmployeeData(String firstName, String middleName, String lastName) {
            this.firstName = firstName;
            this.middleName = middleName;
            this.lastName = lastName;
        }
    }
}