package demo.repository

import demo.domain.BusinessClock
import org.junit.jupiter.api.BeforeEach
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
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Интеграционные тесты для BusinessClockRepository.
 * Использует Testcontainers для запуска PostgreSQL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class BusinessClockRepositoryTest {
    @Autowired
    private lateinit var repository: BusinessClockRepository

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
            registry.add("spring.jpa.hibernate.ddl-auto") { "create-drop" }
        }
    }

    @BeforeEach
    fun setUp() {
        repository.deleteAll()
    }

    @Test
    fun `save сохраняет бизнес-часы`() {
        val clock =
            BusinessClock(
                id = 1,
                flowDate = LocalDate.of(2026, 3, 29),
                updatedAt = LocalDateTime.now(),
            )

        repository.save(clock)
        val found = repository.findById(1L)

        assertTrue(found.isPresent)
        assertEquals(LocalDate.of(2026, 3, 29), found.get().flowDate)
    }

    @Test
    fun `setBusinessDate изменяет дату`() {
        val clock = BusinessClock(id = 1, flowDate = LocalDate.of(2026, 3, 29))
        repository.save(clock)

        repository.setBusinessDate(LocalDate.of(2026, 3, 30))
        val updated = repository.findById(1L).get()

        assertEquals(LocalDate.of(2026, 3, 30), updated.flowDate)
    }

    @Test
    fun `shiftBusinessDateForward сдвигает дату`() {
        val clock = BusinessClock(id = 1, flowDate = LocalDate.of(2026, 3, 29))
        repository.save(clock)

        repository.shiftBusinessDateForward(5)
        val updated = repository.findById(1L).get()

        assertEquals(LocalDate.of(2026, 4, 3), updated.flowDate)
    }

    @Test
    fun `resetBusinessDate сбрасывает на текущую системную дату`() {
        val clock = BusinessClock(id = 1, flowDate = LocalDate.of(2020, 1, 1))
        repository.save(clock)

        repository.resetBusinessDate()
        val updated = repository.findById(1L).get()

        assertEquals(LocalDate.now(), updated.flowDate)
    }

    @Test
    fun `getCurrentBusinessDate возвращает текущую дату`() {
        val clock = BusinessClock(id = 1, flowDate = LocalDate.of(2026, 3, 29))
        repository.save(clock)

        val result = repository.getCurrentBusinessDate()

        assertNotNull(result)
        assertEquals(LocalDate.of(2026, 3, 29), result.flowDate)
    }
}
