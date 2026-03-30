package demo

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

/**
 * Главный класс приложения Demo Application.
 *
 * Демо-приложение демонстрирует:
 * - Обработку заявок с жизненным циклом
 * - Управление дневными лимитами (pre-increment логика)
 * - Демо-передачу файлов (симуляция без реальных файлов)
 * - Quartz Scheduler для фоновых задач
 * - Multi-instance поведение (несколько инстансов работают с одной БД)
 * - Кастомные бизнес-часы (не используют System date)
 *
 * Запуск:
 * ```bash
 * mvn spring-boot:run
 * ```
 *
 * Или с указанием порта:
 * ```bash
 * SERVER_PORT=8081 mvn spring-boot:run
 * ```
 */
@SpringBootApplication
@EnableScheduling
class DemoApplication

/**
 * Точка входа в приложение.
 */
fun main(args: Array<String>) {
    runApplication<DemoApplication>(*args)
}
