package com.example.orders.service;

import com.example.orders.client.TrackingClient;
import com.example.orders.client.dto.TrackingResponse;
import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TrackingServiceTest {

    @Test
    void tracksThroughBulkheadFacade() {
        ResilienceFacade facade = mock(ResilienceFacade.class);
        TrackingClient client = mock(TrackingClient.class);
        when(facade.tracking(any())).thenAnswer(i -> ((Supplier<?>) i.getArgument(0)).get());
        when(client.track("ORD-1"))
            .thenReturn(new TrackingResponse("ORD-1", "ACME", "XYZ", "IN_TRANSIT"));

        TrackingService service = new TrackingService(facade, client);

        assertThat(service.track("ORD-1").state()).isEqualTo("IN_TRANSIT");
        verify(facade).tracking(any());
    }
}
