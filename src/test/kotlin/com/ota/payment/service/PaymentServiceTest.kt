package com.ota.payment.service

import com.ota.common.exception.InvalidStateException
import com.ota.common.exception.NotFoundException
import com.ota.fixture.createPayment
import com.ota.payment.domain.Payment
import com.ota.payment.domain.PaymentStatus
import com.ota.payment.repository.PaymentRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import java.math.BigDecimal

@ExtendWith(MockitoExtension::class)
class PaymentServiceTest {

    @Mock lateinit var paymentRepository: PaymentRepository
    @Mock lateinit var eventPublisher: ApplicationEventPublisher

    @InjectMocks
    lateinit var paymentService: PaymentService

    // --- 결제 생성 ---

    @Test
    fun `결제를 생성하면 PENDING 상태로 저장된다`() {
        // given
        whenever(paymentRepository.save(any<Payment>())).thenAnswer { it.arguments[0] }

        // when
        val payment = paymentService.createPayment(1L, BigDecimal("200000"))

        // then
        assertThat(payment.bookingId).isEqualTo(1L)
        assertThat(payment.amount).isEqualByComparingTo(BigDecimal("200000"))
        assertThat(payment.status).isEqualTo(PaymentStatus.PENDING)
        verify(paymentRepository).save(any())
    }

    // --- 결제 완료 ---

    @Test
    fun `결제를 완료하면 상태가 COMPLETED로 변경되고 이벤트가 발행된다`() {
        // given
        val payment = createPayment(bookingId = 1L)
        whenever(paymentRepository.findByBookingId(1L)).thenReturn(payment)

        // when
        paymentService.completePayment(1L)

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.COMPLETED)
        verify(eventPublisher).publishEvent(argThat<Any> { this is com.ota.payment.event.PaymentCompletedEvent })
    }

    @Test
    fun `존재하지 않는 예약의 결제를 완료하면 예외가 발생한다`() {
        // given
        whenever(paymentRepository.findByBookingId(999L)).thenReturn(null)

        // when & then
        assertThrows<NotFoundException> {
            paymentService.completePayment(999L)
        }
    }

    @Test
    fun `취소된 결제를 완료하면 예외가 발생한다`() {
        // given
        val payment = createPayment(bookingId = 1L, status = PaymentStatus.CANCELLED)
        whenever(paymentRepository.findByBookingId(1L)).thenReturn(payment)

        // when & then
        assertThrows<InvalidStateException> {
            paymentService.completePayment(1L)
        }
    }

    // --- 결제 취소 ---

    @Test
    fun `결제를 취소하면 상태가 CANCELLED로 변경된다`() {
        // given
        val payment = createPayment(bookingId = 1L)
        whenever(paymentRepository.findByBookingId(1L)).thenReturn(payment)

        // when
        paymentService.cancelPayment(1L)

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.CANCELLED)
    }

    @Test
    fun `존재하지 않는 예약의 결제를 취소하면 예외가 발생한다`() {
        // given
        whenever(paymentRepository.findByBookingId(999L)).thenReturn(null)

        // when & then
        assertThrows<NotFoundException> {
            paymentService.cancelPayment(999L)
        }
    }

    // --- 환불 ---

    @Test
    fun `환불하면 상태가 REFUNDED로 변경된다`() {
        // given
        val payment = createPayment(bookingId = 1L, status = PaymentStatus.COMPLETED)
        whenever(paymentRepository.findByBookingId(1L)).thenReturn(payment)

        // when
        paymentService.refund(1L)

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.REFUNDED)
    }

    @Test
    fun `존재하지 않는 예약을 환불하면 예외가 발생한다`() {
        // given
        whenever(paymentRepository.findByBookingId(999L)).thenReturn(null)

        // when & then
        assertThrows<NotFoundException> {
            paymentService.refund(999L)
        }
    }
}
