package com.ota.search.service

import com.ota.accommodation.domain.AccommodationStatus
import com.ota.accommodation.domain.AccommodationType
import com.ota.accommodation.repository.AccommodationRepository
import com.ota.common.exception.InvalidArgumentException
import com.ota.common.exception.NotFoundException
import com.ota.fixture.createAccommodation
import com.ota.fixture.createRoom
import com.ota.fixture.createRoomRate
import com.ota.rate.repository.RoomRateRepository
import com.ota.room.repository.RoomRepository
import com.ota.search.dto.SearchResult
import com.ota.search.dto.SearchSource
import com.ota.search.repository.SearchQueryRepository
import com.ota.supplier.adapter.SupplierAdapter
import com.ota.supplier.client.SupplierClient
import com.ota.supplier.dto.SupplierSearchResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class SearchServiceTest {

    @Mock
    lateinit var searchQueryRepository: SearchQueryRepository

    @Mock
    lateinit var accommodationRepository: AccommodationRepository

    @Mock
    lateinit var roomRepository: RoomRepository

    @Mock
    lateinit var supplierClient: SupplierClient

    @Mock
    lateinit var supplierAdapter: SupplierAdapter

    @Mock
    lateinit var roomRateRepository: RoomRateRepository

    @InjectMocks
    lateinit var searchService: SearchService

    private val checkIn = LocalDate.of(2026, 4, 10)
    private val checkOut = LocalDate.of(2026, 4, 13)
    private val pageable = PageRequest.of(0, 20)

    // --- 숙소 검색 ---

    @Test
    fun `체크인-아웃 날짜로 숙소를 검색하면 자사와 Supplier 결과가 병합된다`() {
        // given
        val localResults = listOf(
            SearchResult(
                accommodationId = 1L,
                accommodationName = "호텔 A",
                accommodationType = AccommodationType.HOTEL,
                region = "서울",
                address = "강남구",
                roomId = 10L,
                roomName = "스탠다드",
                maxOccupancy = 2,
                totalPrice = BigDecimal("300000"),
                minAvailableCount = 3,
            ),
        )
        whenever(
            searchQueryRepository.searchWithAvailability(
                any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), any(),
            ),
        ).thenReturn(PageImpl(localResults, pageable, 1))

        whenever(supplierClient.searchProperties(any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(SupplierSearchResponse(properties = emptyList()))

        val command = SearchCommand(checkIn = checkIn, checkOut = checkOut)

        // when
        val result = searchService.search(command, pageable)

        // then
        assertThat(result.content).hasSize(1)
        assertThat(result.content[0].accommodationName).isEqualTo("호텔 A")
        assertThat(result.content[0].source).isEqualTo(SearchSource.LOCAL)
    }

    @Test
    fun `검색 시 숙박일수를 계산하여 전달한다`() {
        // given
        whenever(
            searchQueryRepository.searchWithAvailability(
                any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), any(),
            ),
        ).thenReturn(PageImpl(emptyList()))

        whenever(supplierClient.searchProperties(any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(SupplierSearchResponse(properties = emptyList()))

        val command = SearchCommand(checkIn = checkIn, checkOut = checkOut)

        // when
        searchService.search(command, pageable)

        // then
        verify(searchQueryRepository).searchWithAvailability(
            checkIn = eq(checkIn),
            checkOut = eq(checkOut),
            nights = eq(3L),
            region = anyOrNull(),
            guestCount = anyOrNull(),
            accommodationType = anyOrNull(),
            minPrice = anyOrNull(),
            maxPrice = anyOrNull(),
            pageable = any(),
        )
    }

    @Test
    fun `검색 시 선택 필터를 전달한다`() {
        // given
        whenever(
            searchQueryRepository.searchWithAvailability(
                any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), any(),
            ),
        ).thenReturn(PageImpl(emptyList()))

        whenever(supplierClient.searchProperties(any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(SupplierSearchResponse(properties = emptyList()))

        val command = SearchCommand(
            checkIn = checkIn,
            checkOut = checkOut,
            region = "서울",
            guestCount = 2,
            minPrice = BigDecimal("100000"),
            maxPrice = BigDecimal("500000"),
            accommodationType = AccommodationType.HOTEL,
        )

        // when
        searchService.search(command, pageable)

        // then
        verify(searchQueryRepository).searchWithAvailability(
            checkIn = eq(checkIn),
            checkOut = eq(checkOut),
            nights = eq(3L),
            region = eq("서울"),
            guestCount = eq(2),
            accommodationType = eq(AccommodationType.HOTEL),
            minPrice = argThat { this.compareTo(BigDecimal("100000")) == 0 },
            maxPrice = argThat { this.compareTo(BigDecimal("500000")) == 0 },
            pageable = eq(pageable),
        )
    }

    @Test
    fun `검색 시 체크아웃이 체크인보다 이전이면 예외가 발생한다`() {
        // given
        val command = SearchCommand(
            checkIn = LocalDate.of(2026, 4, 13),
            checkOut = LocalDate.of(2026, 4, 10),
        )

        // when & then
        assertThrows<InvalidArgumentException> {
            searchService.search(command, pageable)
        }
    }

    @Test
    fun `검색 시 체크인과 체크아웃이 같으면 예외가 발생한다`() {
        // given
        val date = LocalDate.of(2026, 4, 10)
        val command = SearchCommand(checkIn = date, checkOut = date)

        // when & then
        assertThrows<InvalidArgumentException> {
            searchService.search(command, pageable)
        }
    }

    @Test
    fun `검색 시 최소 가격이 최대 가격보다 크면 예외가 발생한다`() {
        // given
        val command = SearchCommand(
            checkIn = checkIn,
            checkOut = checkOut,
            minPrice = BigDecimal("500000"),
            maxPrice = BigDecimal("100000"),
        )

        // when & then
        assertThrows<InvalidArgumentException> {
            searchService.search(command, pageable)
        }
    }

    // --- 숙소 요금 조회 ---

    @Test
    fun `숙소의 객실별 요금을 조회할 수 있다`() {
        // given
        val accommodationId = 1L
        val accommodation = createAccommodation(name = "호텔 A", partnerId = 1L)
        whenever(accommodationRepository.findById(accommodationId)).thenReturn(Optional.of(accommodation))

        val room = createRoom(name = "스탠다드", accommodationId = accommodationId, maxOccupancy = 2)
        whenever(roomRepository.findByAccommodationId(accommodationId)).thenReturn(listOf(room))

        val rates = listOf(
            createRoomRate(roomId = room.id, date = checkIn, price = BigDecimal("100000")),
            createRoomRate(roomId = room.id, date = checkIn.plusDays(1), price = BigDecimal("110000")),
            createRoomRate(roomId = room.id, date = checkIn.plusDays(2), price = BigDecimal("120000")),
        )
        whenever(roomRateRepository.findByRoomIdsAndDateRange(any(), eq(checkIn), eq(checkOut)))
            .thenReturn(rates)

        val command = GetAccommodationRatesCommand(checkIn = checkIn, checkOut = checkOut)

        // when
        val result = searchService.getAccommodationRates(accommodationId, command)

        // then
        assertThat(result.accommodationName).isEqualTo("호텔 A")
        assertThat(result.rooms).hasSize(1)
        assertThat(result.rooms[0].roomName).isEqualTo("스탠다드")
        assertThat(result.rooms[0].rates).hasSize(3)
        assertThat(result.rooms[0].totalPrice).isEqualByComparingTo(BigDecimal("330000"))
    }

    @Test
    fun `존재하지 않는 숙소의 요금을 조회하면 예외가 발생한다`() {
        // given
        whenever(accommodationRepository.findById(999L)).thenReturn(Optional.empty())
        val command = GetAccommodationRatesCommand(checkIn = checkIn, checkOut = checkOut)

        // when & then
        assertThrows<NotFoundException> {
            searchService.getAccommodationRates(999L, command)
        }
    }

    @Test
    fun `비활성 숙소의 요금을 조회하면 예외가 발생한다`() {
        // given
        val accommodation = createAccommodation(status = AccommodationStatus.INACTIVE)
        whenever(accommodationRepository.findById(1L)).thenReturn(Optional.of(accommodation))
        val command = GetAccommodationRatesCommand(checkIn = checkIn, checkOut = checkOut)

        // when & then
        assertThrows<NotFoundException> {
            searchService.getAccommodationRates(1L, command)
        }
    }

    @Test
    fun `요금 조회 시 체크아웃이 체크인보다 이전이면 예외가 발생한다`() {
        // given
        val command = GetAccommodationRatesCommand(
            checkIn = LocalDate.of(2026, 4, 13),
            checkOut = LocalDate.of(2026, 4, 10),
        )

        // when & then
        assertThrows<InvalidArgumentException> {
            searchService.getAccommodationRates(1L, command)
        }
    }

    @Test
    fun `요금이 설정되지 않은 객실은 빈 요금 목록과 0원을 반환한다`() {
        // given
        val accommodationId = 1L
        val accommodation = createAccommodation(name = "호텔 A")
        whenever(accommodationRepository.findById(accommodationId)).thenReturn(Optional.of(accommodation))

        val room = createRoom(name = "스탠다드", accommodationId = accommodationId)
        whenever(roomRepository.findByAccommodationId(accommodationId)).thenReturn(listOf(room))
        whenever(roomRateRepository.findByRoomIdsAndDateRange(any(), eq(checkIn), eq(checkOut)))
            .thenReturn(emptyList())

        val command = GetAccommodationRatesCommand(checkIn = checkIn, checkOut = checkOut)

        // when
        val result = searchService.getAccommodationRates(accommodationId, command)

        // then
        assertThat(result.rooms).hasSize(1)
        assertThat(result.rooms[0].rates).isEmpty()
        assertThat(result.rooms[0].totalPrice).isEqualByComparingTo(BigDecimal.ZERO)
    }
}
