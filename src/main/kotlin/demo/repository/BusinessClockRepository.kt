package demo.repository

import demo.domain.BusinessClock
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Репозиторий для работы с бизнес-часами.
 *
 * Предоставляет методы для управления текущей бизнес-датой.
 * Использует singleton-запись с id=1.
 */
@Repository
interface BusinessClockRepository : JpaRepository<BusinessClock, Long> {
    /**
     * Получает текущую бизнес-дату.
     * Всегда возвращает запись с id=1.
     *
     * @return Текущая бизнес-дата
     */
    @Query("SELECT bc FROM BusinessClock bc WHERE bc.id = 1")
    fun getCurrentBusinessDate(): BusinessClock?

    /**
     * Устанавливает новую бизнес-дату.
     *
     * @param newDate Новая дата
     * @param updatedAt Время обновления
     */
    @Modifying(clearAutomatically = true)
    @Query(
        """
        UPDATE BusinessClock bc 
        SET bc.flowDate = :newDate,
            bc.updatedAt = :updatedAt 
        WHERE bc.id = 1
        """,
    )
    fun setBusinessDate(
        @Param("newDate") newDate: LocalDate,
        @Param("updatedAt") updatedAt: LocalDateTime = LocalDateTime.now(),
    ): Int

    /**
     * Сдвигает бизнес-дату на указанное количество дней вперёд.
     *
     * @param days Количество дней для сдвига
     * @param updatedAt Время обновления
     */
    @Modifying(clearAutomatically = true)
    @Query(
        value = """
        UPDATE business_clock 
        SET flow_date = flow_date + CAST(:days || ' days' AS interval),
            updated_at = :updatedAt 
        WHERE id = 1
    """,
        nativeQuery = true,
    )
    fun shiftBusinessDateForward(
        @Param("days") days: Long,
        @Param("updatedAt") updatedAt: LocalDateTime = LocalDateTime.now(),
    ): Int

    /**
     * Сбрасывает бизнес-дату на текущую системную дату.
     *
     * @param updatedAt Время обновления
     */
    @Modifying(clearAutomatically = true)
    @Query(
        """
        UPDATE BusinessClock bc 
        SET bc.flowDate = CURRENT_DATE,
            bc.updatedAt = :updatedAt 
        WHERE bc.id = 1
    """,
    )
    fun resetBusinessDate(
        @Param("updatedAt") updatedAt: LocalDateTime = LocalDateTime.now(),
    ): Int
}
