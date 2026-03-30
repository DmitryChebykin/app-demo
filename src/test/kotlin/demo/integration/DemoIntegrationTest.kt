package demo.integration

import demo.domain.RequestStatus
import demo.repository.DailyLimitRepository
import demo.repository.ServiceRequestRepository
import demo.service.BusinessClockService
import demo.service.DailyLimitService
import demo.service.ServiceRequestService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpStatus
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.annotation.Transactional
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Интеграционные тесты для всего приложения.
 * Использует Testcontainers для запуска PostgreSQL.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class DemoIntegrationTest {
    @Autowired
    private lateinit var serviceRequestService: ServiceRequestService

    @Autowired
    private lateinit var dailyLimitService: DailyLimitService

    @Autowired
    private lateinit var businessClockService: BusinessClockService

    @Autowired
    private lateinit var serviceRequestRepository: ServiceRequestRepository

    @Autowired
    private lateinit var dailyLimitRepository: DailyLimitRepository

    @Autowired
    private lateinit var restTemplate: TestRestTemplate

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
            registry.add("spring.datasource.url") { postgresContainer.jdbcUrl }
            registry.add("spring.datasource.username") { postgresContainer.username }
            registry.add("spring.datasource.password") { postgresContainer.password }
            registry.add("spring.flyway.enabled") { true }
        }
    }

    @BeforeEach
    @Transactional
    fun setUp() {
        serviceRequestRepository.deleteAll()
        dailyLimitRepository.deleteAll()
        businessClockService.reset()
    }

    @Test
    fun `createBatch создаёт указанное количество заявок`() {
        val requests = serviceRequestService.createBatch(10, "ZIP_UPLOAD")

        assertEquals(10, requests.size)
        requests.forEach {
            assertEquals("ZIP_UPLOAD", it.flowType)
            assertEquals(RequestStatus.NEW, it.status)
        }
    }

    @Test
    fun `dailyLimitService работает с pre-increment логикой`() {

        val flowType = "TEST_LIMIT"

        dailyLimitService.saveLimit(flowType, 3)

        val slot1 = dailyLimitService.acquireSlot(flowType)
        val slot2 = dailyLimitService.acquireSlot(flowType)
        val slot3 = dailyLimitService.acquireSlot(flowType)
        val slot4 = dailyLimitService.acquireSlot(flowType)

        assertTrue(slot1)
        assertTrue(slot2)
        assertTrue(slot3)
        assertTrue(!slot4)

        val limit = dailyLimitService.getLimitInfo(flowType)
        assertNotNull(limit)
        assertEquals(3, limit.successCount)
    }

    @Test
    fun `releaseSlot освобождает слот при ошибке`() {
        val flowType = "RELEASE_TEST"
        dailyLimitService.acquireSlot(flowType)

        dailyLimitService.releaseSlot(flowType)

        val limit = dailyLimitService.getLimitInfo(flowType)
        assertNotNull(limit)
        assertEquals(0, limit.successCount)
    }

    @Test
    fun `businessClock можно сдвигать`() {
        val originalDate = businessClockService.getCurrentDate()

        businessClockService.shiftForward(5)
        val newDate = businessClockService.getCurrentDate()

        assertEquals(originalDate.plusDays(5), newDate)
    }

    @Test
    fun `REST API batch endpoint работает`() {
        val response =
            restTemplate.postForEntity(
                "/api/v1/demo/requests/batch",
                mapOf("count" to 5, "flowType" to "API_TEST"),
                Map::class.java,
            )

        assertEquals(HttpStatus.OK, response.statusCode)
        @Suppress("UNCHECKED_CAST")
        val body = response.body as Map<String, Any>
        assertEquals(true, body["success"])
        assertEquals(5, body["count"])
    }

    @Test
    fun `REST API clock endpoint работает`() {
        val response =
            restTemplate.getForEntity(
                "/api/v1/demo/clock",
                Map::class.java,
            )

        assertEquals(HttpStatus.OK, response.statusCode)
        @Suppress("UNCHECKED_CAST")
        val body = response.body as Map<String, Any>
        assertNotNull(body["currentDate"])
    }

    @Test
    fun `REST API limits endpoint работает`() {
        dailyLimitService.acquireSlot("INFO_TEST")

        val response =
            restTemplate.getForEntity(
                "/api/v1/demo/limits/INFO_TEST",
                Map::class.java,
            )

        assertEquals(HttpStatus.OK, response.statusCode)
        @Suppress("UNCHECKED_CAST")
        val body = response.body as Map<String, Any>
        assertEquals(true, body["exists"])
    }

    @Test
    fun `REST API shift-forward работает`() {
        val originalResponse = restTemplate.getForEntity("/api/v1/demo/clock", Map::class.java)

        @Suppress("UNCHECKED_CAST")
        val originalDate = (originalResponse.body as Map<String, Any>)["currentDate"] as String

        val response =
            restTemplate.postForEntity(
                "/api/v1/demo/clock/shift-forward",
                mapOf("days" to 1),
                Map::class.java,
            )

        assertEquals(HttpStatus.OK, response.statusCode)
        @Suppress("UNCHECKED_CAST")
        val body = response.body as Map<String, Any>
        assertEquals(true, body["success"])
        assertEquals(originalDate, body["oldDate"])
    }

    @Test
    fun `жизненный цикл заявки работает корректно`() {
        val request = serviceRequestService.createRequest("LIFECYCLE_TEST")

        assertEquals(RequestStatus.NEW, request.status)

        val requestId = request.id!!
        serviceRequestService.markReadyToSend(requestId)
        val updated = serviceRequestService.getRequest(requestId)

        assertEquals(RequestStatus.READY_TO_SEND, updated?.status)
    }
}
