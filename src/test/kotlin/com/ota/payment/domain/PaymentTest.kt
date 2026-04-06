package com.ota.payment.domain

import com.ota.common.exception.InvalidStateException
import com.ota.fixture.createPayment
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PaymentTest {

    @Test
    fun `PENDING 상태에서 완료할 수 있다`() {
        // given
        val payment = createPayment(status = PaymentStatus.PENDING)

        // when
        payment.complete()

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.COMPLETED)
    }

    @Test
    fun `COMPLETED 상태에서 완료하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.COMPLETED)

        // when & then
        assertThrows<InvalidStateException> { payment.complete() }
    }

    @Test
    fun `CANCELLED 상태에서 완료하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.CANCELLED)

        // when & then
        assertThrows<InvalidStateException> { payment.complete() }
    }

    @Test
    fun `REFUNDED 상태에서 완료하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.REFUNDED)

        // when & then
        assertThrows<InvalidStateException> { payment.complete() }
    }

    // --- cancel ---

    @Test
    fun `PENDING 상태에서 취소할 수 있다`() {
        // given
        val payment = createPayment(status = PaymentStatus.PENDING)

        // when
        payment.cancel()

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.CANCELLED)
    }

    @Test
    fun `COMPLETED 상태에서 취소하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.COMPLETED)

        // when & then
        assertThrows<InvalidStateException> { payment.cancel() }
    }

    @Test
    fun `CANCELLED 상태에서 취소하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.CANCELLED)

        // when & then
        assertThrows<InvalidStateException> { payment.cancel() }
    }

    // --- refund ---

    @Test
    fun `COMPLETED 상태에서 환불할 수 있다`() {
        // given
        val payment = createPayment(status = PaymentStatus.COMPLETED)

        // when
        payment.refund()

        // then
        assertThat(payment.status).isEqualTo(PaymentStatus.REFUNDED)
    }

    @Test
    fun `PENDING 상태에서 환불하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.PENDING)

        // when & then
        assertThrows<InvalidStateException> { payment.refund() }
    }

    @Test
    fun `REFUNDED 상태에서 환불하면 예외가 발생한다`() {
        // given
        val payment = createPayment(status = PaymentStatus.REFUNDED)

        // when & then
        assertThrows<InvalidStateException> { payment.refund() }
    }
}
