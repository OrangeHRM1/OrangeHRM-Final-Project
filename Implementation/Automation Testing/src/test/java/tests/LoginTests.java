package tests;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.SessionNotCreatedException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 * login tests for the public OrangeHRM demo environment.
 * The demo page itself displays the Admin / admin123 test credentials.
 */
public class LoginTests {

    private static final String LOGIN_URL =
            "https://opensource-demo.orangehrmlive.com/web/index.php/auth/login";
    private static final String DASHBOARD_URL =
            "https://opensource-demo.orangehrmlive.com/web/index.php/dashboard/index";
    private static final String LOGIN_PATH = "/auth/login";
    private static final String DASHBOARD_PATH = "/dashboard/index";

    private static final String VALID_USERNAME = "Admin";
    private static final String VALID_PASSWORD = "admin123";
    private static final String INVALID_CREDENTIALS_TEXT = "Invalid credentials";
    private static final String REQUIRED_TEXT = "Required";

    private static final int MAX_START_ATTEMPTS = 3;

    // Locators observed on OrangeHRM demo page.
    private final By usernameField = By.name("username");
    private final By passwordField = By.name("password");
    private final By loginButton = By.className("orangehrm-login-button");
    private final By invalidCredentialsMessage =
            By.xpath("//*[normalize-space()='Invalid credentials']");
    private final By requiredMessages = By.cssSelector(".oxd-input-group__message");
    private final By dashboardHeading =
            By.cssSelector(".oxd-topbar-header-breadcrumb-module");
    private final By userDropdown = By.cssSelector(".oxd-userdropdown-tab");
    private final By logoutMenuItem =
            By.xpath("//a[@role='menuitem' and normalize-space()='Logout']");

    private WebDriver driver;
    private WebDriverWait wait;

    /** Chrome options that make startup more reliable on Windows. */
    private ChromeOptions buildOptions() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--remote-allow-origins=*");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-gpu");
        options.addArguments("--disable-extensions");
        return options;
    }

    /** Starts Chrome, retrying when the session cannot be created. */
    private WebDriver startBrowser() {
        WebDriverException lastFailure = null;
        for (int attempt = 1; attempt <= MAX_START_ATTEMPTS; attempt++) {
            try {
                return new ChromeDriver(buildOptions());
            } catch (SessionNotCreatedException e) {
                lastFailure = e;
                // Give Chrome / chromedriver a moment to release resources.
                try {
                    Thread.sleep(2000L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw lastFailure != null
                ? lastFailure
                : new WebDriverException("Could not start Chrome.");
    }

    @BeforeMethod(alwaysRun = true)
    public void openLoginPage() {
        driver = startBrowser();
        wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        driver.manage().window().maximize();
        driver.get(LOGIN_URL);
        wait.until(ExpectedConditions.visibilityOfElementLocated(usernameField));
    }

    @AfterMethod(alwaysRun = true)
    public void closeBrowser() {
        if (driver != null) {
            try {
                driver.quit();
            } catch (WebDriverException ignored) {
                // The browser may already have closed after a navigation failure.
            } finally {
                driver = null;
                wait = null;
            }
        }
    }

    // Reusable actions and assertions.

    private void enterUsername(String username) {
        WebElement field = wait.until(
                ExpectedConditions.visibilityOfElementLocated(usernameField));
        field.clear();
        field.sendKeys(username);
    }

    private void enterPassword(String password) {
        WebElement field = wait.until(
                ExpectedConditions.visibilityOfElementLocated(passwordField));
        field.clear();
        field.sendKeys(password);
    }

    private void clickLogin() {
        wait.until(ExpectedConditions.elementToBeClickable(loginButton)).click();
    }

    private void login(String username, String password) {
        enterUsername(username);
        enterPassword(password);
        clickLogin();
    }

    private void assertDashboardIsDisplayed() {
        wait.until(ExpectedConditions.urlContains(DASHBOARD_PATH));
        WebElement heading = wait.until(
                ExpectedConditions.visibilityOfElementLocated(dashboardHeading));
        Assert.assertEquals(heading.getText().trim(), "Dashboard",
                "The dashboard heading should identify the authenticated page.");
    }

    private void assertInvalidCredentialsMessage() {
        WebElement message = wait.until(
                ExpectedConditions.visibilityOfElementLocated(invalidCredentialsMessage));
        Assert.assertEquals(message.getText().trim(), INVALID_CREDENTIALS_TEXT);
        Assert.assertTrue(driver.getCurrentUrl().contains(LOGIN_PATH),
                "A failed login should remain on the login route.");
    }

    private void assertLoginWasRejected() {
        wait.until(d -> isDisplayed(d.findElements(invalidCredentialsMessage))
                || isDisplayed(d.findElements(requiredMessages)));
        Assert.assertTrue(isDisplayed(driver.findElements(invalidCredentialsMessage))
                        || isDisplayed(driver.findElements(requiredMessages)),
                "Expected a visible OrangeHRM login validation or authentication error.");
        Assert.assertTrue(driver.getCurrentUrl().contains(LOGIN_PATH),
                "Rejected credentials must not open the dashboard.");
    }

    private boolean isDisplayed(List<WebElement> elements) {
        for (WebElement element : elements) {
            if (element.isDisplayed()) {
                return true;
            }
        }
        return false;
    }

    private void assertRequiredMessageFor(By inputLocator) {
        WebElement field = driver.findElement(inputLocator);
        WebElement inputGroup = field.findElement(
                By.xpath("./ancestor::div[contains(@class,'oxd-input-group')][1]"));
        WebElement message = wait.until(d -> {
            List<WebElement> messages = inputGroup.findElements(
                    By.cssSelector(".oxd-input-group__message"));
            for (WebElement candidate : messages) {
                if (candidate.isDisplayed()) {
                    return candidate;
                }
            }
            return null;
        });
        Assert.assertEquals(message.getText().trim(), REQUIRED_TEXT,
                "OrangeHRM should show Required for this empty field.");
    }

    private void assertLoginFormIsDisplayed() {
        wait.until(ExpectedConditions.urlContains(LOGIN_PATH));
        Assert.assertTrue(
                wait.until(ExpectedConditions.visibilityOfElementLocated(usernameField)).isDisplayed());
        Assert.assertTrue(driver.findElement(passwordField).isDisplayed());
    }

    private void logout() {
        wait.until(ExpectedConditions.elementToBeClickable(userDropdown)).click();
        wait.until(ExpectedConditions.elementToBeClickable(logoutMenuItem)).click();
        assertLoginFormIsDisplayed();
    }

    // LOGIN-01: Valid Username and Password
    @Test
    public void validUsernameAndPassword() {
        login(VALID_USERNAME, VALID_PASSWORD);
        assertDashboardIsDisplayed();
    }

    // LOGIN-02: Invalid Username
    @Test
    public void invalidUsernameShowsGenericError() {
        login("wrongUser", VALID_PASSWORD);
        assertInvalidCredentialsMessage();
    }

    // LOGIN-03: Invalid Password
    @Test
    public void invalidPasswordShowsGenericError() {
        login(VALID_USERNAME, "wrongPassword");
        assertInvalidCredentialsMessage();
    }

    // LOGIN-04: Invalid Username and Password
    @Test
    public void invalidUsernameAndPasswordShowGenericError() {
        login("wrongUser", "wrongPassword");
        assertInvalidCredentialsMessage();
    }

    // LOGIN-05: Empty Username
    @Test
    public void emptyUsernameShowsRequiredMessage() {
        enterUsername("");
        enterPassword(VALID_PASSWORD);
        clickLogin();
        assertRequiredMessageFor(usernameField);
    }

    // LOGIN-06: Empty Password
    @Test
    public void emptyPasswordShowsRequiredMessage() {
        enterUsername(VALID_USERNAME);
        enterPassword("");
        clickLogin();
        assertRequiredMessageFor(passwordField);
    }

    // LOGIN-07: Empty Username and Password
    @Test
    public void emptyUsernameAndPasswordShowRequiredMessages() {
        login("", "");
        assertRequiredMessageFor(usernameField);
        assertRequiredMessageFor(passwordField);
    }

    // LOGIN-08: Login After a Failed Attempt
    @Test
    public void successfulLoginAfterFailedAttempt() {
        login("wrongUser", "wrongPassword");
        assertInvalidCredentialsMessage();

        login(VALID_USERNAME, VALID_PASSWORD);
        assertDashboardIsDisplayed();
    }

    // LOGIN-09: Username With Spaces (whitespace-only input)
    @Test
    public void whitespaceOnlyUsernameIsRejected() {
        login("   ", VALID_PASSWORD);
        assertLoginWasRejected();
    }

    // LOGIN-10: Password With Spaces (whitespace-only input)
    @Test
    public void whitespaceOnlyPasswordIsRejected() {
        login(VALID_USERNAME, "   ");
        assertLoginWasRejected();
    }

    // LOGIN-11: Username With Special Characters
    @Test (groups = {"A"})
    public void usernameWithSpecialCharactersIsRejected() {
        login("@#$%^&*", VALID_PASSWORD);
        assertInvalidCredentialsMessage();
    }

    // LOGIN-12: Very Long Username (500 characters)
    @Test
    public void veryLongUsernameIsRejected() {
        login("A".repeat(500), VALID_PASSWORD);
        assertInvalidCredentialsMessage();
    }

    // LOGIN-13: Very Long Password (500 characters)
    @Test
    public void veryLongPasswordIsRejected() {
        login(VALID_USERNAME, "A".repeat(500));
        assertInvalidCredentialsMessage();
    }

    // LOGIN-14: Verify Login Page Title
    @Test
    public void loginPageTitleIsOrangeHrm() {
        Assert.assertEquals(driver.getTitle(), "OrangeHRM");
    }

    // LOGIN-15: Verify Username Field Visibility
    @Test
    public void usernameFieldIsVisible() {
        Assert.assertTrue(
                wait.until(ExpectedConditions.visibilityOfElementLocated(usernameField)).isDisplayed());
    }

    // LOGIN-16: Verify Password Field Visibility
    @Test
    public void passwordFieldIsVisible() {
        Assert.assertTrue(
                wait.until(ExpectedConditions.visibilityOfElementLocated(passwordField)).isDisplayed());
    }

    // LOGIN-17: Verify Login Button Visibility
    @Test
    public void loginButtonIsVisible() {
        Assert.assertTrue(
                wait.until(ExpectedConditions.visibilityOfElementLocated(loginButton)).isDisplayed());
    }

    // LOGIN-18: Verify Password Is Masked
    @Test
    public void passwordFieldIsMasked() {
        String type = driver.findElement(passwordField).getAttribute("type");
        Assert.assertEquals(type, "password");
    }

    // LOGIN-19: Verify All Login Fields Are Enabled
    @Test
    public void allLoginFieldsAreEnabled() {
        Assert.assertTrue(driver.findElement(usernameField).isEnabled());
        Assert.assertTrue(driver.findElement(passwordField).isEnabled());
        Assert.assertTrue(driver.findElement(loginButton).isEnabled());
    }

    // LOGIN-20: Login Using Enter Key
    @Test
    public void loginUsingEnterKey() {
        enterUsername(VALID_USERNAME);
        enterPassword(VALID_PASSWORD);
        driver.findElement(passwordField).sendKeys(Keys.ENTER);
        assertDashboardIsDisplayed();
    }

    // LOGIN-21: Successful Logout
    @Test
    public void successfulLogoutReturnsToLoginPage() {
        login(VALID_USERNAME, VALID_PASSWORD);
        assertDashboardIsDisplayed();
        logout();
    }

    // LOGIN-22: Access Dashboard Without Login
    @Test
    public void dashboardRedirectsToLoginWithoutAuthentication() {
        driver.get(DASHBOARD_URL);
        assertLoginFormIsDisplayed();
        Assert.assertFalse(driver.getCurrentUrl().contains(DASHBOARD_PATH));
    }

    // LOGIN-23: Refresh Page After Successful Login
    @Test
    public void refreshAfterSuccessfulLoginKeepsDashboardAccessible() {
        login(VALID_USERNAME, VALID_PASSWORD);
        assertDashboardIsDisplayed();

        driver.navigate().refresh();
        assertDashboardIsDisplayed();
    }

    // LOGIN-24: Verify Dashboard Is Not Accessible After Logout
    @Test
    public void dashboardRedirectsToLoginAfterLogout() {
        login(VALID_USERNAME, VALID_PASSWORD);
        assertDashboardIsDisplayed();
        logout();

        driver.get(DASHBOARD_URL);
        assertLoginFormIsDisplayed();
        Assert.assertFalse(driver.getCurrentUrl().contains(DASHBOARD_PATH));
    }
}