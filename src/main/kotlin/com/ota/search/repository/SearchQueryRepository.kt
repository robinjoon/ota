package com.ota.search.repository

import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType
import com.ota.search.dto.SearchResult
import jakarta.persistence.EntityManager
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate

@Repository
class SearchQueryRepository(
    private val entityManager: EntityManager,
) {

    fun searchWithAvailability(
        checkIn: LocalDate,
        checkOut: LocalDate,
        nights: Long,
        region: String?,
        guestCount: Int?,
        accommodationType: AccommodationType?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
        pageable: Pageable,
    ): Page<SearchResult> {
        val baseJpql = buildBaseJpql(region, guestCount, accommodationType, minPrice, maxPrice)
        val dataJpql = """
            SELECT NEW com.ota.search.dto.SearchResult(
                a.id, a.name, a.type, a.region, a.address,
                r.id, r.name, r.maxOccupancy,
                SUM(rr.price), MIN(ri.availableCount)
            )
            $baseJpql
        """.trimIndent()

        val dataQuery = entityManager.createQuery(dataJpql, SearchResult::class.java)
        setParameters(dataQuery, checkIn, checkOut, nights, region, guestCount, accommodationType, minPrice, maxPrice)
        dataQuery.firstResult = pageable.offset.toInt()
        dataQuery.maxResults = pageable.pageSize

        val results = dataQuery.resultList

        val total = if (results.size < pageable.pageSize && pageable.offset == 0L) {
            results.size.toLong()
        } else {
            countResults(baseJpql, checkIn, checkOut, nights, region, guestCount, accommodationType, minPrice, maxPrice)
        }

        return PageImpl(results, pageable, total)
    }

    private fun countResults(
        baseJpql: String,
        checkIn: LocalDate,
        checkOut: LocalDate,
        nights: Long,
        region: String?,
        guestCount: Int?,
        accommodationType: AccommodationType?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
    ): Long {
        val countJpql = """
            SELECT a.id, r.id
            $baseJpql
        """.trimIndent()

        val countQuery = entityManager.createQuery(countJpql)
        setParameters(countQuery, checkIn, checkOut, nights, region, guestCount, accommodationType, minPrice, maxPrice)

        return countQuery.resultList.size.toLong()
    }

    private fun buildBaseJpql(
        region: String?,
        guestCount: Int?,
        accommodationType: AccommodationType?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
    ): String {
        val sb = StringBuilder()
        sb.append(
            """
            FROM com.ota.accommodation.domain.Accommodation a
            JOIN com.ota.room.domain.Room r ON r.accommodationId = a.id
            JOIN com.ota.rate.domain.RoomRate rr ON rr.roomId = r.id
                AND rr.date >= :checkIn AND rr.date < :checkOut
            JOIN com.ota.inventory.domain.RoomInventory ri ON ri.roomId = r.id
                AND ri.date = rr.date
            WHERE a.status = :activeStatus
            """.trimIndent(),
        )

        if (region != null) sb.append(" AND a.region = :region")
        if (guestCount != null) sb.append(" AND r.maxOccupancy >= :guestCount")
        if (accommodationType != null) sb.append(" AND a.type = :accommodationType")

        sb.append(" GROUP BY a.id, a.name, a.type, a.region, a.address, r.id, r.name, r.maxOccupancy")
        sb.append(" HAVING MIN(ri.availableCount) >= 1 AND COUNT(rr.date) = :nights")

        if (minPrice != null) sb.append(" AND SUM(rr.price) >= :minPrice")
        if (maxPrice != null) sb.append(" AND SUM(rr.price) <= :maxPrice")

        return sb.toString()
    }

    private fun setParameters(
        query: jakarta.persistence.Query,
        checkIn: LocalDate,
        checkOut: LocalDate,
        nights: Long,
        region: String?,
        guestCount: Int?,
        accommodationType: AccommodationType?,
        minPrice: BigDecimal?,
        maxPrice: BigDecimal?,
    ) {
        query.setParameter("activeStatus", AccommodationStatus.ACTIVE)
        query.setParameter("checkIn", checkIn)
        query.setParameter("checkOut", checkOut)
        query.setParameter("nights", nights)
        if (region != null) query.setParameter("region", region)
        if (guestCount != null) query.setParameter("guestCount", guestCount)
        if (accommodationType != null) query.setParameter("accommodationType", accommodationType)
        if (minPrice != null) query.setParameter("minPrice", minPrice)
        if (maxPrice != null) query.setParameter("maxPrice", maxPrice)
    }
}
