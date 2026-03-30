package demo.repository

import demo.domain.DailyLimit
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Интеграционные тесты для DailyLimitRepository.
 * Использует Testcontainers для запуска PostgreSQL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class DailyLimitRepositoryTest {
    @Autowired
    private lateinit var repository: DailyLimitRepository

    companion object {
        @Container
        private val postgresContainer =
            PostgreSQLContainer<Nothing>("postgres:16-alpine").apply {
                withDatabaseName("test_db")
                withUsername("test_user")
                withPassword("test_password")
            }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgresContainer::getJdbcUrl)
            registry.add("spring.datasource.username", postgresContainer::getUsername)
            registry.add("spring.datasource.password", postgresContainer::getPassword)
            registry.add("spring.jpa.hibernate.ddl-auto", { "create-drop" })
        }
    }

    @Test
    fun `save сохраняет и находит лимит`() {
        val today = LocalDate.now()
        val limit =
            DailyLimit(
                limitDate = today,
                flowType = "ZIP_UPLOAD",
                maxCount = 300,
                successCount = 0,
            )

        repository.save(limit)
        val found = repository.findByLimitDateAndFlowType(today, "ZIP_UPLOAD")

        assertNotNull(found)
        assertEquals(300, found.maxCount)
        assertEquals(0, found.successCount)
    }

    @Test
    fun `acquireSlot увеличивает счётчик`() {
        val today = LocalDate.now()
        val limit =
            DailyLimit(
                limitDate = today,
                flowType = "TEST_TYPE",
                maxCount = 10,
                successCount = 0,
            )
        repository.save(limit)

        val acquired = repository.acquireSlot(today, "TEST_TYPE")

        assertEquals(1, acquired)
        val updated = repository.findByLimitDateAndFlowType(today, "TEST_TYPE")
        assertEquals(1, updated?.successCount)
    }

    @Test
    fun `acquireSlot возвращает 0 когда лимит исчерпан`() {
        val today = LocalDate.now()
        val limit =
            DailyLimit(
                limitDate = today,
                flowType = "LIMITED",
                maxCount = 1,
                successCount = 1,
            )
        repository.save(limit)

        val acquired = repository.acquireSlot(today, "LIMITED")

        assertEquals(0, acquired)
    }

    @Test
    fun `releaseSlot уменьшает счётчик`() {
        val today = LocalDate.now()
        val limit =
            DailyLimit(
                limitDate = today,
                flowType = "RELEASE_TEST",
                maxCount = 10,
                successCount = 5,
            )
        repository.save(limit)

        val released = repository.releaseSlot(today, "RELEASE_TEST")

        assertEquals(1, released)
        val updated = repository.findByLimitDateAndFlowType(today, "RELEASE_TEST")
        assertEquals(4, updated?.successCount)
    }

    @Test
    fun `releaseSlot не уходит ниже нуля`() {
        val today = LocalDate.now()
        val limit =
            DailyLimit(
                limitDate = today,
                flowType = "ZERO_TEST",
                maxCount = 10,
                successCount = 0,
            )
        repository.save(limit)

        val released = repository.releaseSlot(today, "ZERO_TEST")

        assertEquals(0, released)
    }

    @Test
    fun `findByLimitDate находит все лимиты на дату`() {
        val today = LocalDate.now()
        repository.save(DailyLimit(today, "TYPE_A", 100, 10))
        repository.save(DailyLimit(today, "TYPE_B", 200, 20))

        val limits = repository.findByLimitDate(today)

        assertEquals(2, limits.size)
    }

    @Test
    fun `acquireSlot работает атомарно`() {
        val today = LocalDate.now()
        repository.save(DailyLimit(today, "ATOMIC", 5, 0))

        var acquiredCount = 0
        repeat(10) {
            if (repository.acquireSlot(today, "ATOMIC") > 0) {
                acquiredCount++
            }
        }

        assertEquals(5, acquiredCount)
    }
}
