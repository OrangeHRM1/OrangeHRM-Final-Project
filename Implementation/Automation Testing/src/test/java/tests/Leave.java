package tests;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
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

public class Leave {

    private static final String LOGIN_URL =
            "https://opensource-demo.orangehrmlive.com/";

    private static final String USERNAME = "Admin";
    private static final String PASSWORD = "admin123";

    private static final Duration WAIT_TIMEOUT = Duration.ofSeconds(20);

    private static final By USERNAME_FIELD =
            By.name("username");

    private static final By PASSWORD_FIELD =
            By.name("password");

    private static final By LOGIN_BUTTON =
            By.xpath("//button[@type='submit']");

    private static final By LEAVE_MENU =
            By.xpath("//span[normalize-space()='Leave']");

    private static final By LEAVE_LIST_LINK =
            By.xpath("//a[normalize-space()='Leave List']");

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeMethod
    public void setUp() {

        ChromeOptions options = new ChromeOptions();

        options.addArguments(
                "--window-size=1440,1000",
                "--no-sandbox",
                "--disable-dev-shm-usage"
        );

        if (Boolean.getBoolean("headless")) {
            options.addArguments("--headless=new");
        }

        String configuredBinary =
                System.getProperty("webdriver.chrome.binary");

        if (configuredBinary != null && !configuredBinary.trim().isEmpty()) {
            options.setBinary(configuredBinary);
        }

        driver = new ChromeDriver(options);

        wait = new WebDriverWait(driver, WAIT_TIMEOUT);

        loginAndOpenLeaveList();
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

    @Test(description = "TC-LV-001 - Verify Leave List page opens successfully")
    public void verifyLeaveListPageOpens() {

        Assert.assertTrue(
                driver.getCurrentUrl().contains("viewLeaveList"),
                "Leave List page did not open successfully"
        );

        Assert.assertTrue(
                isTextPresent("Leave List"),
                "Leave List title is not displayed"
        );
    }

    @Test(description = "TC-LV-002 - Verify Leave List search filters are displayed")
    public void verifyLeaveListSearchFilters() {

        Assert.assertTrue(isTextPresent("From Date"),
                "From date filter is not displayed");

        Assert.assertTrue(isTextPresent("To Date"),
                "To date filter is not displayed");

        Assert.assertTrue(isTextPresent("Status"),
                "Status filter is not displayed");

        Assert.assertTrue(isTextPresent("Leave Type"),
                "Leave Type filter is not displayed");

        Assert.assertTrue(isTextPresent("Employee Name"),
                "Employee Name filter is not displayed");

        Assert.assertTrue(isTextPresent("Sub Unit"),
                "Sub Unit filter is not displayed");
    }

    @Test(description = "TC-LV-003 - Verify Search and Reset buttons are displayed")
    public void verifySearchAndResetButtons() {

        Assert.assertTrue(
                isElementDisplayed(By.xpath("//button[normalize-space()='Search']")),
                "Search button is not displayed"
        );

        Assert.assertTrue(
                isElementDisplayed(By.xpath("//button[normalize-space()='Reset']")),
                "Reset button is not displayed"
        );
    }

    @Test(description = "TC-LV-004 - Verify Leave List table is displayed")
    public void verifyLeaveListTable() {

        WebElement table = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.xpath("//div[@role='table']")
                )
        );

        Assert.assertTrue(
                table.isDisplayed(),
                "Leave List table is not displayed"
        );

        Assert.assertTrue(isTextPresent("Date"),
                "Date column is not displayed");

        Assert.assertTrue(isTextPresent("Employee Name"),
                "Employee column is not displayed");

        Assert.assertTrue(isTextPresent("Leave Type"),
                "Leave Type column is not displayed");

        Assert.assertTrue(isTextPresent("Status"),
                "Status column is not displayed");
    }

    private void loginAndOpenLeaveList() {

        driver.get(LOGIN_URL);

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(USERNAME_FIELD)
        ).sendKeys(USERNAME);

        driver.findElement(PASSWORD_FIELD).sendKeys(PASSWORD);

        wait.until(
                ExpectedConditions.elementToBeClickable(LOGIN_BUTTON)
        ).click();

        wait.until(
                ExpectedConditions.visibilityOfElementLocated(LEAVE_MENU)
        );

        wait.until(
                ExpectedConditions.elementToBeClickable(LEAVE_MENU)
        ).click();

        wait.until(
                ExpectedConditions.elementToBeClickable(LEAVE_LIST_LINK)
        ).click();

        wait.until(
                ExpectedConditions.urlContains("viewLeaveList")
        );
    }

    private boolean isTextPresent(String text) {

        try {
            return wait.until(
                    ExpectedConditions.visibilityOfElementLocated(
                            By.xpath("//*[normalize-space()='" + text + "']")
                    )
            ).isDisplayed();

        } catch (Exception e) {
            return false;
        }
    }

    private boolean isElementDisplayed(By locator) {

        try {
            return wait.until(
                    ExpectedConditions.visibilityOfElementLocated(locator)
            ).isDisplayed();

        } catch (Exception e) {
            return false;
        }
    }

    private void captureFailureScreenshot(String testName) {

        try {
            Path screenshotDirectory =
                    Paths.get("target", "failure-screenshots");

            Files.createDirectories(screenshotDirectory);

            String timestamp = LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
            );

            Path screenshotPath = screenshotDirectory.resolve(
                    testName + "_" + timestamp + ".png"
            );

            byte[] screenshot =
                    ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);

            Files.write(screenshotPath, screenshot);

            System.out.println(
                    "Failure screenshot saved: " + screenshotPath.toAbsolutePath()
            );

        } catch (IOException e) {
            System.out.println(
                    "Could not save failure screenshot: " + e.getMessage()
            );
        }
    }
}