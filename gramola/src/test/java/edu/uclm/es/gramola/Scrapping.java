/*
package edu.uclm.es.gramola;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;

public class Scrapping {
    WebDriver driver= new ChromeDriver();
    JavascriptExecutor js= (JavascriptExecutor) driver;
    driver.get("https://mercadona.es");
    driver.manage().window().maximize();
    WebElement btnCookies = driver.findElement(By.xpath("//button[contains(text(),'Aceptar')]"));
    btnCookies.click();
    WebElement cajaCodigoPostal= driver.findElement(By.xpath("//input[@id='js-zip-code-input']"));
    cajaCodigoPostal.sendKeys("13001");
    driver .findElement(By.xpath("//button[@class='btn btn--primary js-zip-code-submit']")).click();
    js.executeScript("window.scrollBy(0,500)");
     Thread.sleep(5000);

    List<WebElement> productos = driver.findElements(By.xpath("//div[@class='product-list__item']"));
    for (WebElement producto : productos) {
        WebElement h4 = producto.findElement(By.tagName("h4"));
        System.out.println(h4.getText());
        //libro pagina 166 mirar y coger ese codigo
        //mirar si callback es componente 
        WebElement imagen= producto.findElement(By.tagName("img"));
        String urlImagen= imagen.getAttribute("src");
        
        downloadPicture(urlImagen, h4.getText()+".jpg");

    }
    private static void downloadPicture(String urlString, String fileName) {
        try (InputStream in = new URL(urlString).openStream()) {
            Files.copy(in, Paths.get(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
}
*/
