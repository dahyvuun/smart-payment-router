package com.dahyvuun.payment_router.gateway;

import com.dahyvuun.payment_router.domain.PaymentRoute;
import com.dahyvuun.payment_router.domain.Transaction;
import org.springframework.stereotype.Component;

/**
 * 외부 PG 호출 지점. 아직 실제 PG는 연동하지 않았고 항상 성공한다.
 * 실패 시에는 ExternalApiException을 던지도록 구현한다.
 */
@Component
public class PaymentGateway {

    public void approve(Transaction transaction, PaymentRoute route) {
        // TODO: 실제 PG 연동
    }
}
