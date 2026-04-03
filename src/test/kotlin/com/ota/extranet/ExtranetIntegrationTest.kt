package com.ota.extranet

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExtranetIntegrationTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var objectMapper: ObjectMapper

    private var partnerId: Long = 0
    private var accommodationId: Long = 0
    private var roomId: Long = 0

    @BeforeEach
    fun setUp() {
        // 파트너 등록
        val partnerResult = mockMvc.perform(
            post("/api/admin/partners")
                .header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"businessName":"테스트호텔","contactName":"홍길동","email":"test@hotel.com","phone":"010-1234-5678"}"""),
        ).andExpect(status().isCreated)
            .andReturn()
        partnerId = extractId(partnerResult.response.contentAsString)

        // 숙소 등록
        val accommodationResult = mockMvc.perform(
            post("/api/extranet/accommodations")
                .header("X-User-Id", partnerId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"테스트숙소","type":"HOTEL","region":"서울","address":"강남구 테헤란로 1"}"""),
        ).andExpect(status().isCreated)
            .andReturn()
        accommodationId = extractId(accommodationResult.response.contentAsString)

        // 객실 등록
        val roomResult = mockMvc.perform(
            post("/api/extranet/accommodations/$accommodationId/rooms")
                .header("X-User-Id", partnerId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"디럭스 더블","standardOccupancy":2,"maxOccupancy":3,"bedType":"DOUBLE"}"""),
        ).andExpect(status().isCreated)
            .andReturn()
        roomId = extractId(roomResult.response.contentAsString)
    }

    private fun extractId(json: String): Long {
        val map: Map<String, Any?> = objectMapper.readValue(json)
        val data = map["data"] as Map<*, *>
        return (data["id"] as Number).toLong()
    }

    private fun expectForbidden(requestBuilder: org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder) {
        mockMvc.perform(requestBuilder)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.data").doesNotExist())
            .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
    }

    @Nested
    inner class `시나리오1_전체_흐름` {

        @Test
        fun `파트너 상세 조회`() {
            mockMvc.perform(
                get("/api/admin/partners/$partnerId")
                    .header("X-User-Role", "ADMIN"),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.businessName").value("테스트호텔"))
        }

        @Test
        fun `내 숙소 목록 조회`() {
            mockMvc.perform(
                get("/api/extranet/accommodations")
                    .header("X-User-Id", partnerId),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("테스트숙소"))
        }

        @Test
        fun `숙소 정보 수정 후 조회`() {
            mockMvc.perform(
                put("/api/extranet/accommodations/$accommodationId")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"수정된숙소","description":"새 설명"}"""),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.name").value("수정된숙소"))

            mockMvc.perform(
                get("/api/extranet/accommodations/$accommodationId")
                    .header("X-User-Id", partnerId),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.name").value("수정된숙소"))
                .andExpect(jsonPath("$.data.description").value("새 설명"))
        }

        @Test
        fun `객실 수정 후 목록 조회`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"스위트룸","description":"넓은 객실"}"""),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.name").value("스위트룸"))

            mockMvc.perform(
                get("/api/extranet/accommodations/$accommodationId/rooms")
                    .header("X-User-Id", partnerId),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data[0].name").value("스위트룸"))
        }

        @Test
        fun `요금 설정 후 조회`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-10":100000,"2026-04-11":120000,"2026-04-12":80000}}"""),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.length()").value(3))

            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].price").value(100000))
        }

        @Test
        fun `재고 설정 후 조회`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{"2026-04-10":5,"2026-04-11":3,"2026-04-12":5}}"""),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.length()").value(3))

            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].totalCount").value(5))
                .andExpect(jsonPath("$.data[0].availableCount").value(5))
        }
    }

    @Nested
    inner class `시나리오2_소유권_검증` {

        private var otherPartnerId: Long = 0

        @BeforeEach
        fun setUpOtherPartner() {
            val result = mockMvc.perform(
                post("/api/admin/partners")
                    .header("X-User-Role", "ADMIN")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessName":"다른호텔","contactName":"김철수","email":"other@hotel.com"}"""),
            ).andExpect(status().isCreated).andReturn()
            otherPartnerId = extractId(result.response.contentAsString)
        }

        @Test
        fun `다른 파트너의 숙소 상세 조회 시 403`() {
            mockMvc.perform(
                get("/api/extranet/accommodations/$accommodationId")
                    .header("X-User-Id", otherPartnerId),
            )
                .andExpect(status().isForbidden)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
        }

        @Test
        fun `다른 파트너의 숙소 수정 시 403`() {
            expectForbidden(
                put("/api/extranet/accommodations/$accommodationId")
                    .header("X-User-Id", otherPartnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"해킹","description":null}"""),
            )
        }

        @Test
        fun `다른 파트너의 객실 목록 조회 시 403`() {
            expectForbidden(
                get("/api/extranet/accommodations/$accommodationId/rooms")
                    .header("X-User-Id", otherPartnerId),
            )
        }

        @Test
        fun `다른 파트너의 객실 수정 시 403`() {
            expectForbidden(
                put("/api/extranet/rooms/$roomId")
                    .header("X-User-Id", otherPartnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"해킹","description":null}"""),
            )
        }

        @Test
        fun `다른 파트너의 요금 설정 시 403`() {
            expectForbidden(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", otherPartnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-10":100000}}"""),
            )
        }

        @Test
        fun `다른 파트너의 요금 조회 시 403`() {
            expectForbidden(
                get("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", otherPartnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
        }

        @Test
        fun `다른 파트너의 재고 설정 시 403`() {
            expectForbidden(
                put("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", otherPartnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{"2026-04-10":5}}"""),
            )
        }

        @Test
        fun `다른 파트너의 재고 조회 시 403`() {
            expectForbidden(
                get("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", otherPartnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
        }

        @Test
        fun `다른 파트너의 숙소 목록에 내 숙소가 안 보인다`() {
            mockMvc.perform(
                get("/api/extranet/accommodations")
                    .header("X-User-Id", otherPartnerId),
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.length()").value(0))
        }
    }

    @Nested
    inner class `시나리오3_upsert_검증` {

        @Test
        fun `요금 재설정 시 해당 날짜만 변경된다`() {
            // 초기 설정: 3일치 10만원
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-10":100000,"2026-04-11":100000,"2026-04-12":100000}}"""),
            ).andExpect(status().isOk)

            // 4/11만 12만���으로 재설정
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-11":120000}}"""),
            ).andExpect(status().isOk)

            // 조회 검증
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].price").value(100000))
                .andExpect(jsonPath("$.data[1].price").value(120000))
                .andExpect(jsonPath("$.data[2].price").value(100000))
        }

        @Test
        fun `재고 재설정 시 해당 날짜만 변경된다`() {
            // 초기 설정: 3일치 5개
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{"2026-04-10":5,"2026-04-11":5,"2026-04-12":5}}"""),
            ).andExpect(status().isOk)

            // 4/11만 3개로 재설정
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{"2026-04-11":3}}"""),
            ).andExpect(status().isOk)

            // 조회 검증
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-13"),
            )
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].totalCount").value(5))
                .andExpect(jsonPath("$.data[1].totalCount").value(3))
                .andExpect(jsonPath("$.data[2].totalCount").value(5))
        }
    }

    @Nested
    inner class `시나리오4_에러_응답` {

        @Test
        fun `숙소 등록 시 name 빈 값 400`() {
            mockMvc.perform(
                post("/api/extranet/accommodations")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"","type":"HOTEL","region":"서울","address":"강남구"}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
        }

        @Test
        fun `객실 등록 시 maxOccupancy가 standardOccupancy 미만이면 400`() {
            mockMvc.perform(
                post("/api/extranet/accommodations/$accommodationId/rooms")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"객실","standardOccupancy":3,"maxOccupancy":2,"bedType":"DOUBLE"}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `요금 설정 시 가격 0원이면 400`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-10":0}}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `요금 설정 시 빈 rates map 400`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{}}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `재고 설정 시 빈 inventories map 400`() {
            mockMvc.perform(
                put("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{}}"""),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `존재하지 않는 파트너로 숙소 등록 시 404`() {
            mockMvc.perform(
                post("/api/extranet/accommodations")
                    .header("X-User-Id", 99999)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"숙소","type":"HOTEL","region":"서울","address":"강남구"}"""),
            )
                .andExpect(status().isNotFound)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("PARTNER_NOT_FOUND"))
        }

        @Test
        fun `존재하지 않는 숙소에 객실 등록 시 404`() {
            mockMvc.perform(
                post("/api/extranet/accommodations/99999/rooms")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"객실","standardOccupancy":2,"maxOccupancy":3,"bedType":"DOUBLE"}"""),
            )
                .andExpect(status().isNotFound)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("ACCOMMODATION_NOT_FOUND"))
        }

        @Test
        fun `존재하지 않는 roomId로 객실 수정 시 404`() {
            mockMvc.perform(
                put("/api/extranet/rooms/99999")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"name":"객실","description":null}"""),
            )
                .andExpect(status().isNotFound)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("ROOM_NOT_FOUND"))
        }

        @Test
        fun `존재하지 않는 roomId로 요금 설정 시 404`() {
            mockMvc.perform(
                put("/api/extranet/rooms/99999/rates")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"rates":{"2026-04-10":100000}}"""),
            )
                .andExpect(status().isNotFound)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("ROOM_NOT_FOUND"))
        }

        @Test
        fun `존재하지 않는 roomId로 재고 설정 시 404`() {
            mockMvc.perform(
                put("/api/extranet/rooms/99999/inventory")
                    .header("X-User-Id", partnerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"inventories":{"2026-04-10":5}}"""),
            )
                .andExpect(status().isNotFound)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("ROOM_NOT_FOUND"))
        }

        @Test
        fun `파트너 등록 시 중복 이메일 409`() {
            mockMvc.perform(
                post("/api/admin/partners")
                    .header("X-User-Role", "ADMIN")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"businessName":"다른호텔","contactName":"김철수","email":"test@hotel.com"}"""),
            )
                .andExpect(status().isConflict)
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_EMAIL"))
        }

        @Test
        fun `재고 조회 시 checkIn이 checkOut 이후이면 400`() {
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-13")
                    .param("checkOut", "2026-04-10"),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `요금 조회 시 checkIn이 checkOut 이후이면 400`() {
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-13")
                    .param("checkOut", "2026-04-10"),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `재고 조회 시 checkIn과 checkOut이 같으면 400`() {
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/inventory")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-10"),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }

        @Test
        fun `요금 조회 시 checkIn과 checkOut이 같으면 400`() {
            mockMvc.perform(
                get("/api/extranet/rooms/$roomId/rates")
                    .header("X-User-Id", partnerId)
                    .param("checkIn", "2026-04-10")
                    .param("checkOut", "2026-04-10"),
            )
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.success").value(false))
        }
    }
}
