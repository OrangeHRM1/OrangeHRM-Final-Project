package tests;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * Independent dashboard and navigation tests for the OrangeHRM open-source demo.
 * The demo login page itself displayed the default demo credentials used here.
 */
public class DashboardTests {

    private static final String LOGIN_URL =
            "https://opensource-demo.orangehrmlive.com/web/index.php/auth/login";
    private static final String DASHBOARD_PATH = "/web/index.php/dashboard/index";
    private static final Duration WAIT_TIMEOUT = Duration.ofSeconds(20);

    private static final String USERNAME =
            System.getProperty("orangehrm.username", "Admin");
    private static final String PASSWORD =
            System.getProperty("orangehrm.password", "admin123");

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeMethod(alwaysRun = true)
    public void setUpAndLogIn() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--start-maximized");
        if (Boolean.parseBoolean(System.getProperty("headless", "false"))) {
            options.addArguments("--headless=new", "--window-size=1440,1000");
        }

        driver = new ChromeDriver(options);
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        wait = new WebDriverWait(driver, WAIT_TIMEOUT);

        driver.get(LOGIN_URL);
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("username")))
                .sendKeys(USERNAME);
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("password")))
                .sendKeys(PASSWORD);
        wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("button.orangehrm-login-button"))).click();

        wait.until(ExpectedConditions.urlContains(DASHBOARD_PATH));
        waitForDashboardHeading();
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        if (driver != null) {
            driver.quit();
            driver = null;
        }
    }

    @Test(description = "TC-DSH-01 | Dashboard heading and sidebar are displayed")
    public void dashboardHeadingAndSidebarAreDisplayed() {
        WebElement heading = waitForDashboardHeading();
        assertTrue(heading.isDisplayed(), "Dashboard heading should be visible");
        assertEquals(heading.getText().trim(), "Dashboard");

        WebElement sidebar = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("ul.oxd-main-menu")));
        assertTrue(sidebar.isDisplayed(), "Sidebar should be visible");
        assertTrue(sidebar.findElements(By.cssSelector("a.oxd-main-menu-item")).size() > 0,
                "Sidebar should contain module navigation items");
    }

    @Test(description = "TC-DSH-02 | All in-scope dashboard widgets are displayed")
    public void allRequiredDashboardWidgetsAreDisplayed() {
        String[] widgetHeadings = {
                "Time at Work",
                "My Actions",
                "Quick Launch",
                "Buzz Latest Posts",
                "Employees on Leave Today",
                "Employee Distribution by Sub Unit",
                "Employee Distribution by Location"
        };

        for (String widgetHeading : widgetHeadings) {
            WebElement heading = wait.until(ExpectedConditions.visibilityOfElementLocated(
                    By.xpath("//div[contains(@class,'orangehrm-dashboard-widget-name')][normalize-space(.)='"
                            + widgetHeading + "']")));
            assertTrue(heading.isDisplayed(),
                    "Dashboard widget should be visible: " + widgetHeading);
        }
    }

    @Test(description = "TC-DSH-03 | Admin sidebar item opens System Users")
    public void adminSidebarOpensSystemUsers() {
        assertSidebarNavigation("Admin", "/web/index.php/admin/viewSystemUsers", "System Users");
    }

    @Test(description = "TC-DSH-04 | PIM sidebar item opens Employee Information")
    public void pimSidebarOpensEmployeeList() {
        assertSidebarNavigation("PIM", "/web/index.php/pim/viewEmployeeList", "Employee Information");
    }

    @Test(description = "TC-DSH-05 | Leave sidebar item opens Leave List")
    public void leaveSidebarOpensLeaveList() {
        assertSidebarNavigation("Leave", "/web/index.php/leave/viewLeaveList", "Leave List");
    }

    @Test(description = "TC-DSH-06 | Assign Leave Quick Launch opens its destination")
    public void assignLeaveQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("Assign Leave", "/web/index.php/leave/assignLeave");
    }

    @Test(description = "TC-DSH-07 | Leave List Quick Launch opens its destination")
    public void leaveListQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("Leave List", "/web/index.php/leave/viewLeaveList");
    }

    @Test(description = "TC-DSH-08 | Timesheets Quick Launch opens its destination")
    public void timesheetsQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("Timesheets", "/web/index.php/time/viewEmployeeTimesheet");
    }

    @Test(description = "TC-DSH-09 | Apply Leave Quick Launch opens its destination")
    public void applyLeaveQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("Apply Leave", "/web/index.php/leave/applyLeave");
    }

    @Test(description = "TC-DSH-10 | My Leave Quick Launch opens its destination")
    public void myLeaveQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("My Leave", "/web/index.php/leave/viewMyLeaveList");
    }

    @Test(description = "TC-DSH-11 | My Timesheet Quick Launch opens its destination")
    public void myTimesheetQuickLaunchOpensDestination() {
        assertQuickLaunchNavigation("My Timesheet", "/web/index.php/time/viewMyTimesheet");
    }

    private WebElement waitForDashboardHeading() {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("h6.oxd-topbar-header-breadcrumb-module")));
    }

    private void assertSidebarNavigation(String itemName, String expectedPath,
                                         String expectedPageIdentifier) {
        assertTrue(driver.getCurrentUrl().contains(DASHBOARD_PATH),
                "Each sidebar test must start on the Dashboard");

        By sidebarItem = By.xpath(
                "//ul[contains(@class,'oxd-main-menu')]//a[contains(@class,'oxd-main-menu-item')][normalize-space(.)='"
                        + itemName + "']");
        WebElement item = wait.until(ExpectedConditions.elementToBeClickable(sidebarItem));
        assertTrue(item.isDisplayed(), "Sidebar item should be visible: " + itemName);
        item.click();

        wait.until(ExpectedConditions.urlContains(expectedPath));
        assertTrue(driver.getCurrentUrl().contains(expectedPath),
                "Unexpected URL after clicking " + itemName + ": " + driver.getCurrentUrl());

        WebElement pageIdentifier = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("h5.oxd-table-filter-title")));
        assertEquals(pageIdentifier.getText().trim(), expectedPageIdentifier,
                "Destination page identifier should match for " + itemName);
    }

    private void assertQuickLaunchNavigation(String actionName, String expectedPath) {
        assertTrue(driver.getCurrentUrl().contains(DASHBOARD_PATH),
                "Each Quick Launch test must start on the Dashboard");

        By quickLaunchButton = By.cssSelector(
                "button.orangehrm-quick-launch-icon[title='" + actionName + "']");
        WebElement button = wait.until(ExpectedConditions.visibilityOfElementLocated(quickLaunchButton));
        assertTrue(button.isDisplayed(), "Quick Launch action should be visible: " + actionName);
        wait.until(ExpectedConditions.elementToBeClickable(quickLaunchButton)).click();

        wait.until(ExpectedConditions.urlContains(expectedPath));
        assertTrue(driver.getCurrentUrl().contains(expectedPath),
                "Unexpected URL after " + actionName + ": " + driver.getCurrentUrl());
    }
}
