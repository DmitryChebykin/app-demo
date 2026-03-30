package demo.repository

import demo.domain.RequestStatus
import demo.domain.ServiceRequest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.data.domain.PageRequest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Интеграционные тесты для ServiceRequestRepository.
 * Использует Testcontainers для запуска PostgreSQL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class ServiceRequestRepositoryTest {
    @Autowired
    private lateinit var repository: ServiceRequestRepository

    companion object {
        @Container
        private val postgresContainer = run {
            val disableTestcontainers = System.getProperty("testcontainers.disabled", "false").toBoolean() ||
                    System.getenv("TESTCONTAINERS_DISABLED")?.toBoolean() ?: false
            
            if (!disableTestcontainers) {
                PostgreSQLContainer<Nothing>("postgres:16-alpine").apply {
                    withDatabaseName("test_db")
                    withUsername("test_user")
                    withPassword("test_password")
                }
            } else {
                null
            }
        }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            if (postgresContainer != null) {
                registry.add("spring.datasource.url", postgresContainer::getJdbcUrl)
                registry.add("spring.datasource.username", postgresContainer::getUsername)
                registry.add("spring.datasource.password", postgresContainer::getPassword)
                registry.add("spring.jpa.hibernate.ddl-auto", { "create-drop" })
            } else {
                registry.add("spring.datasource.url", { "jdbc:h2:mem:testdb" })
                registry.add("spring.datasource.username", { "sa" })
                registry.add("spring.datasource.password", { "" })
                registry.add("spring.datasource.driver-class-name", { "org.h2.Driver" })
                registry.add("spring.jpa.database-platform", { "org.hibernate.dialect.H2Dialect" })
                registry.add("spring.jpa.hibernate.ddl-auto", { "create-drop" })
            }
        }
    }

    @Test
    fun `save сохраняет и находит заявку`() {
        val request =
            ServiceRequest(
                externalId = "TEST-001",
                flowType = "ZIP_UPLOAD",
                status = RequestStatus.NEW,
                payload = """{"test": true}""",
                sendAttempts = 0,
                businessDate = LocalDate.now(),
            )

        val saved = repository.save(request)
        val found = repository.findById(saved.id!!)

        assertTrue(found.isPresent)
        assertEquals("TEST-001", found.get().externalId)
        assertEquals("ZIP_UPLOAD", found.get().flowType)
        assertEquals(RequestStatus.NEW, found.get().status)
    }

    @Test
    fun `findByStatus находит заявки по статусу`() {
        repeat(3) { index ->
            repository.save(
                ServiceRequest(
                    externalId = "NEW-$index",
                    flowType = "ZIP_UPLOAD",
                    status = RequestStatus.NEW,
                    businessDate = LocalDate.now(),
                ),
            )
        }
        repository.save(
            ServiceRequest(
                externalId = "SENT-1",
                flowType = "ZIP_UPLOAD",
                status = RequestStatus.SENT,
                businessDate = LocalDate.now(),
            ),
        )

        val newRequests = repository.findByStatus(RequestStatus.NEW, PageRequest.of(0, 10))

        assertEquals(3, newRequests.size)
        newRequests.forEach { assertEquals(RequestStatus.NEW, it.status) }
    }

    @Test
    fun `existsByExternalId проверяет существование`() {
        val request =
            ServiceRequest(
                externalId = "UNIQUE-001",
                flowType = "ZIP_UPLOAD",
                status = RequestStatus.NEW,
                businessDate = LocalDate.now(),
            )
        repository.save(request)

        assertTrue(repository.existsByExternalId("UNIQUE-001"))
    }

    @Test
    fun `countByStatus подсчитывает заявки`() {
        repeat(5) { index ->
            repository.save(
                ServiceRequest(
                    externalId = "COUNT-$index",
                    flowType = "ZIP_UPLOAD",
                    status = RequestStatus.SENT,
                    businessDate = LocalDate.now(),
                ),
            )
        }

        val count = repository.countByStatus(RequestStatus.SENT)

        assertTrue(count >= 5)
    }

    @Test
    fun `findByFlowTypeAndBusinessDate находит по типу и дате`() {
        val today = LocalDate.now()
        repository.save(
            ServiceRequest(
                externalId = "FLOW-1",
                flowType = "SPECIAL_TYPE",
                status = RequestStatus.NEW,
                businessDate = today,
            ),
        )

        val results = repository.findByFlowTypeAndBusinessDate("SPECIAL_TYPE", LocalDate.now())

        assertEquals(1, results.size)
        assertEquals("SPECIAL_TYPE", results[0].flowType)
    }
}
