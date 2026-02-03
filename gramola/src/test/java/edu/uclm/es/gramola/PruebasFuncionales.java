package edu.uclm.es.gramola;

import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Duration;
import java.util.ArrayList;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

// Importación necesaria para levantar el servidor
import org.springframework.boot.test.context.SpringBootTest;
import io.github.bonigarcia.wdm.WebDriverManager;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class PruebasFuncionales {

    private WebDriver driver;
    private WebDriverWait wait;
    private String urlBase = "http://127.0.0.1:4200"; 

    @BeforeEach
    public void setUp() {
        WebDriverManager.chromedriver().setup();
        driver = new ChromeDriver();
        driver.manage().window().maximize();
        wait = new WebDriverWait(driver, Duration.ofSeconds(30));
    }

    /**
     * ESCENARIO 1: PAGO EXITOSO
     * Verifica que la canción aparece en "Pistas siguientes" tras pagar bien.
     */
    @Test
    @Order(1)
    public void testEscenario1_PagoExitoso() throws InterruptedException {
        System.out.println("--- INICIANDO ESCENARIO 1: PAGO EXITOSO ---");
        
        iniciarSesionYSpotify();
        String pestañaBar = driver.getWindowHandle();

        abrirPestañaCliente();
        String cancion = "Dinamo"; 
        buscarYSeleccionarCancion(cancion);

        // Pago en Stripe
        wait.until(ExpectedConditions.elementToBeClickable(By.id("btn-prepay"))).click();
        rellenarStripe("4242424242424242"); 
        driver.findElement(By.id("submit")).click();

        gestionarAlerta();

        // --- VERIFICACIÓN EN LA COLA (Pistas siguientes) ---
        driver.switchTo().window(pestañaBar);
        
        // Selector para la tarjeta 
        By xpathBotonRecargarQueue = By.xpath("//article[descendant::h3[contains(text(), 'Pistas siguientes')]]//button[contains(text(), 'Recargar')]");
        By xpathListaQueue = By.xpath("//article[descendant::h3[contains(text(), 'Pistas siguientes')]]//div[contains(@class, 'list')]");

        System.out.println("Verificando canción en la cola de Pistas Siguientes...");
        
        boolean encontrada = false;
        for (int i = 0; i < 6; i++) {
            // Pulsamos recargar en la sección de cola de Spotify
            try {
                driver.findElement(xpathBotonRecargarQueue).click();
            } catch (Exception e) { System.out.println("No se pudo recargar en este intento."); }
            
            Thread.sleep(3000); // Pausa para que la cola se actualice
            
            String textoLista = driver.findElement(xpathListaQueue).getText();
            System.out.println("Contenido Cola (Intento " + (i+1) + "): " + textoLista);
            
            if (textoLista.toLowerCase().contains(cancion.toLowerCase())) {
                encontrada = true;
                break;
            }
        }
        
        assertTrue(encontrada, "Error: La canción '" + cancion + "' no apareció en Pistas Siguientes.");
        System.out.println("--- ESCENARIO 1 COMPLETADO CON ÉXITO ---");
    }

    /**
     * ESCENARIO 2: PAGO FALLIDO
     * Reinicia navegador y empieza de cero para probar el error.
     */
    @Test
    @Order(2)
    public void testEscenario2_PagoFallido() throws InterruptedException {
        System.out.println("--- INICIANDO ESCENARIO 2: PAGO FALLIDO (DESDE CERO) ---");

        iniciarSesionYSpotify();
        abrirPestañaCliente();
        buscarYSeleccionarCancion("Creep");

        wait.until(ExpectedConditions.elementToBeClickable(By.id("btn-prepay"))).click();
        rellenarStripe("4000000000000002"); // Tarjeta rechazada por Stripe
        driver.findElement(By.id("submit")).click();

        String msg = gestionarAlerta();
        assertTrue(msg.toLowerCase().contains("rechazada") || msg.toLowerCase().contains("error"), 
                   "No se mostró el error de pago esperado.");
        
        System.out.println("--- ESCENARIO 2 COMPLETADO CON ÉXITO ---");
    }

    // --- MÉTODOS AUXILIARES ---

    private void iniciarSesionYSpotify() {
        driver.get("https://accounts.spotify.com/es/login");
        String sp_dc = "AQDUQ3SYgSYy2PUvDTLsnOmbHOPTgXAW5IgPcFd5xjmtY_3TdSBGFtI4b10sxuSF5t5ZJN8anVx2_SrbyJpjLcYMRUDRXuuTA7YKMbL7-sDDMyaIIx95oC6wOCL8HStbyKmKpYYGI7CfYC1oZv8-s5MerUDcet8ZomSH-so5EMNQst07xqd_6zyg40M_p1YjTdOBUbnZYrb0hDFXj8I";
        driver.manage().addCookie(new Cookie("sp_dc", sp_dc));
        driver.navigate().refresh();

        driver.get(urlBase + "/login");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("email"))).sendKeys("alvarillooo6@gmail.com");
        driver.findElement(By.id("password")).sendKeys("Alvaro123");
        driver.findElement(By.cssSelector("button.btn-primary")).click();

        try {
            wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[contains(., 'Aceptar')]"))).click();
        } catch (Exception e) {}
        wait.until(ExpectedConditions.urlContains("/music"));
    }

    private void abrirPestañaCliente() {
        ((JavascriptExecutor) driver).executeScript("window.open()");
        ArrayList<String> pestañas = new ArrayList<>(driver.getWindowHandles());
        driver.switchTo().window(pestañas.get(pestañas.size() - 1));
        driver.get(urlBase + "/gramola-cliente/alvaro");
    }

    private void buscarYSeleccionarCancion(String cancion) {
        WebElement input = wait.until(ExpectedConditions.visibilityOfElementLocated(By.xpath("//input[@placeholder='Ej: Bohemian Rhapsody']")));
        input.sendKeys(cancion);
        driver.findElement(By.xpath("//button[contains(text(), 'Buscar')]")).click();
        wait.until(ExpectedConditions.elementToBeClickable(By.className("btn-add"))).click();
        wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[contains(text(), 'Confirmar pago')]"))).click();
    }

    private void rellenarStripe(String numero) throws InterruptedException {
        wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("#card-element iframe")));
        driver.switchTo().frame(driver.findElement(By.cssSelector("#card-element iframe")));
        WebElement cardInput = wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("cardnumber")));
        cardInput.clear();
        for (char c : numero.toCharArray()) { cardInput.sendKeys(String.valueOf(c)); Thread.sleep(60); }
        driver.findElement(By.name("exp-date")).sendKeys("1226");
        driver.findElement(By.name("cvc")).sendKeys("123");
        driver.findElement(By.name("postal")).sendKeys("12345");
        driver.switchTo().defaultContent();
    }

    private String gestionarAlerta() {
        wait.until(ExpectedConditions.alertIsPresent());
        Alert alert = driver.switchTo().alert();
        String texto = alert.getText();
        alert.accept();
        return texto;
    }

    @AfterEach
    public void tearDown() {
        if (driver != null) {
            driver.quit(); // Cierra el navegador completamente tras cada test
        }
    }
}