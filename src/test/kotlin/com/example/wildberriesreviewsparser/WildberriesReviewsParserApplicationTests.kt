package com.example.wildberriesreviewsparser
import com.opencsv.CSVWriter
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.openqa.selenium.By
import org.openqa.selenium.JavascriptExecutor
import org.openqa.selenium.WebDriver
import org.openqa.selenium.chrome.ChromeDriver
import org.openqa.selenium.chrome.ChromeOptions
import java.io.File
import java.io.FileWriter

import org.springframework.boot.test.context.SpringBootTest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.*

@SpringBootTest
class WildberriesReviewsParserApplicationTests {

    private lateinit var driver: WebDriver

    @BeforeEach
    fun setUp() {
        System.setProperty("webdriver.chrome.driver", "drivers/chromedriver-win64/chromedriver.exe")

        val options = ChromeOptions()
        options.setBinary("drivers/chrome-win64/chrome.exe")
        options.addArguments("--headless=new")
        options.addArguments("--no-sandbox")
        options.addArguments("--disable-dev-shm-usage")
        options.addArguments("--remote-allow-origins=*")
        options.addArguments("--disable-blink-features=AutomationControlled")
        options.setExperimentalOption("useAutomationExtension", false)
        options.setExperimentalOption("excludeSwitches", arrayOf("enable-automation"))

        driver = ChromeDriver(options)
    }

    @Test
    fun parseReviewsAndSaveToCsv() {
        val url = "https://www.wildberries.ru/catalog/521896959/feedbacks?imtId=234818091&size=720932801"
        driver.get(url)

        // Прокрутка вниз
        repeat(6) {
            (driver as JavascriptExecutor).executeScript("window.scrollTo(0, document.body.scrollHeight);")
            Thread.sleep(2500)
        }

        // Находим все отзывы по itemprop="review"
        val reviews = driver.findElements(By.cssSelector("li[itemprop='review']"))
        println("Найдено отзывов: ${reviews.size}")

        val outputFile = File("output/reviews.csv")
        outputFile.parentFile.mkdirs()

        CSVWriter(FileWriter(outputFile, Charsets.UTF_8)).use { writer ->
            writer.writeNext(arrayOf("Дата", "Автор", "Текст", "Оценка", "Фото", "Видео", "Теги"))

            for (review in reviews) {
                try {
                    // Автор
                    val author = review.findElement(By.cssSelector("p.feedback__header")).text

                    // Дата
                    val rawDate = review.findElements(By.cssSelector("div.feedback__date")).firstOrNull()?.text ?: "Неизвестно"
                    val normalizedDate = parseRelativeDate(rawDate)

                    // Текст
                    val textElements = review.findElements(By.cssSelector("p[itemprop='reviewBody'], p.feedback__text"))
                    val text = if (textElements.isNotEmpty()) textElements[0].text else ""

                    // Оценка
                    val ratingSpan = review.findElement(By.cssSelector("span.feedback__rating"))
                    val ratingClass = ratingSpan.getAttribute("class")
                    val rating = ratingClass.substringAfter("star").takeWhile { it.isDigit() }.ifEmpty { "0" }

                    // Фото
                    val photoCount = review.findElements(By.cssSelector("ul.feedback__photos li.feedback__photo")).size

                    // Видео
                    val hasVideo = review.findElements(By.cssSelector("button.feedback__video-btn")).isNotEmpty()

                    // Теги
                    val tags = mutableListOf<String>()
                    val lowerText = text.lowercase()
                    if (lowerText.contains("достоинства")) tags.add("Достоинства")
                    if (lowerText.contains("недостатки")) tags.add("Недостатки")
                    if (lowerText.contains("комментарий")) tags.add("Комментарий")

                    writer.writeNext(arrayOf(normalizedDate, author, text, rating, photoCount.toString(), hasVideo.toString(), tags.joinToString("; ")))
                } catch (e: Exception) {
                    println("Ошибка при парсинге отзыва: ${e.message}")
                }
            }
        }
    }

    fun parseRelativeDate(input: String): String {
        val now = LocalDate.now()
        val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))

        return when {
            input.startsWith("Сегодня") -> {
                val timePart = input.substringAfter(", ").trim()
                "${now.format(formatter)}, $timePart"
            }
            input.startsWith("Вчера") -> {
                val timePart = input.substringAfter(", ").trim()
                "${now.minusDays(1).format(formatter)}, $timePart"
            }
            else -> input
        }
    }

    @AfterEach
    fun tearDown() {
        driver.quit()
    }
}

