package com.zigzag.sizz.events.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.zigzag.sizz.common.service.StorageService;
import com.zigzag.sizz.events.service.EventFormService.FieldAnswer;
import com.zigzag.sizz.events.service.EventFormService.ValidatedAnswers;

class EventFormServiceTest {
    @Test
    void removesTheFirstDocumentWhenTheSecondUploadFails() {
        StorageService storage = mock(StorageService.class);
        var documentStorage = new EventDocumentStorage(storage);
        var service = new EventFormService(null, null, null, null, null, null, documentStorage);
        var document = new EventDocumentStorage.Document(new byte[] {1},
                new EventDocumentStorage.DocumentType("application/pdf", ".pdf"));
        var documents = new LinkedHashMap<UUID, FieldAnswer<EventDocumentStorage.Document>>();
        documents.put(UUID.randomUUID(), new FieldAnswer<>("Primera constancia", document));
        documents.put(UUID.randomUUID(), new FieldAnswer<>("Segunda constancia", document));
        var firstKey = ArgumentCaptor.forClass(String.class);
        doNothing().doThrow(new IllegalStateException("Upload failed"))
                .when(storage).upload(firstKey.capture(), any(byte[].class), eq("application/pdf"));

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(IllegalStateException.class,
                    () -> service.saveAnswers(UUID.randomUUID(), new ValidatedAnswers(Map.of(), documents)));
            for (var cleanup : TransactionSynchronizationManager.getSynchronizations()) {
                cleanup.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            verify(storage).delete(firstKey.getAllValues().getFirst());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
