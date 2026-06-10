package com.forwardos.ingestion;

import com.forwardos.domain.*;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.orchestrator.OrchestrationEventPublisher;
import com.forwardos.repository.EmailInboxRepository;
import com.forwardos.repository.EmailIngestionLogRepository;
import com.forwardos.repository.DocumentRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.upload.FileStorageService;
import com.forwardos.util.EncryptionUtil;
import jakarta.mail.*;
import jakarta.mail.search.FlagTerm;
import org.apache.commons.io.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Properties;
import java.util.UUID;

@Service
public class IMapPollerService {

    private static final Logger log = LoggerFactory.getLogger(IMapPollerService.class);

    private final EmailInboxRepository inboxRepository;
    private final EmailIngestionLogRepository logRepository;
    private final DocumentStateService stateService;
    private final DocumentRepository documentRepository;
    private final TenantRepository tenantRepository;
    private final FileStorageService fileStorageService;
    private final EncryptionUtil encryptionUtil;
    private final OrchestrationEventPublisher eventPublisher;

    public IMapPollerService(EmailInboxRepository inboxRepository,
                             EmailIngestionLogRepository logRepository,
                             DocumentStateService stateService,
                             DocumentRepository documentRepository,
                             TenantRepository tenantRepository,
                             FileStorageService fileStorageService,
                             EncryptionUtil encryptionUtil,
                             OrchestrationEventPublisher eventPublisher) {
        this.inboxRepository = inboxRepository;
        this.logRepository = logRepository;
        this.stateService = stateService;
        this.documentRepository = documentRepository;
        this.tenantRepository = tenantRepository;
        this.fileStorageService = fileStorageService;
        this.encryptionUtil = encryptionUtil;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(fixedDelay = 300000) // 5 minutes
    public void pollAllInboxes() {
        log.info("[IMAP] Starting polling cycle for all active inboxes");
        inboxRepository.findAll().forEach(inbox -> {
            if (inbox.getIsActive()) {
                pollInbox(inbox);
            }
        });
    }

    private void pollInbox(EmailInbox inbox) {
        log.info("[IMAP] Polling inbox: {}", inbox.getEmailAddress());
        try {
            String password = encryptionUtil.decrypt(inbox.getImapPasswordEncrypted());
            Properties props = new Properties();
            props.put("mail.store.protocol", "imaps");
            props.put("mail.imaps.host", inbox.getImapHost());
            props.put("mail.imaps.port", String.valueOf(inbox.getImapPort()));
            props.put("mail.imaps.ssl.enable", "true");

            Session session = Session.getInstance(props);
            Store store = session.getStore("imaps");
            store.connect(inbox.getImapUsername(), password);

            Folder folder = store.getFolder("INBOX");
            folder.open(Folder.READ_ONLY);

            Message[] messages = folder.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
            for (Message message : messages) {
                processMessage(inbox, message);
            }

            inbox.setLastPoll(Instant.now());
            inboxRepository.save(inbox);
            folder.close(false);
            store.close();
        } catch (Exception e) {
            log.error("[IMAP] Failed to poll inbox {}: {}", inbox.getEmailAddress(), e.getMessage());
        }
    }

    @Transactional
    protected void processMessage(EmailInbox inbox, Message message) {
        try {
            String messageId = null;
            if (message.getHeader("Message-ID") != null && message.getHeader("Message-ID").length > 0) {
                messageId = message.getHeader("Message-ID")[0];
            }
            if (messageId == null) {
                messageId = UUID.randomUUID().toString();
            }

            if (logRepository.existsByInboxIdAndMessageId(inbox.getId(), messageId)) {
                log.info("[IMAP] Skipping duplicate message {}", messageId);
                return;
            }

            EmailIngestionLog ingestionLog = EmailIngestionLog.builder()
                    .tenantId(inbox.getTenantId())
                    .inboxId(inbox.getId())
                    .messageId(messageId)
                    .subject(message.getSubject())
                    .sender(message.getFrom()[0].toString())
                    .status("PROCESSED")
                    .build();

            int attachmentsFound = 0;
            if (message.getContent() instanceof Multipart) {
                Multipart multipart = (Multipart) message.getContent();
                for (int i = 0; i < multipart.getCount(); i++) {
                    BodyPart bodyPart = multipart.getBodyPart(i);
                    if (Part.ATTACHMENT.equalsIgnoreCase(bodyPart.getDisposition()) || bodyPart.getFileName() != null) {
                        try {
                            String filename = bodyPart.getFileName();
                            byte[] bytes = IOUtils.toByteArray(bodyPart.getInputStream());
                            String contentType = bodyPart.getContentType();

                            // Get tenant
                            Tenant tenant = tenantRepository.findById(inbox.getTenantId())
                                    .orElseThrow(() -> new IllegalStateException("Tenant not found: " + inbox.getTenantId()));

                            // Create document record
                            Document doc = Document.builder()
                                    .tenant(tenant)
                                    .docType("BILL_OF_LADING")
                                    .originalFilename(filename)
                                    .fileSize((long) bytes.length)
                                    .contentType(contentType)
                                    .build();
                            doc = documentRepository.save(doc);

                            // Store file to B2/local storage
                            String fileUrl = fileStorageService.storeOriginalBytes(
                                    bytes,
                                    filename,
                                    inbox.getTenantId(),
                                    doc.getId(),
                                    contentType
                            );
                            doc.setStoragePath(fileUrl);
                            documentRepository.save(doc);

                            // Create processing state and publish OCR task
                            DocumentProcessingState state = stateService.createInitialState(
                                    inbox.getTenantId(), doc.getId(), fileUrl);
                            eventPublisher.publishNextStep(state.getId(), com.forwardos.domain.enums.ProcessingStep.OCR);

                            attachmentsFound++;
                            log.info("[IMAP] Processed attachment: {} for tenantId={}", filename, inbox.getTenantId());
                        } catch (Exception e) {
                            log.error("[IMAP] Failed to process attachment: {}", e.getMessage());
                        }
                    }
                }
            }
            ingestionLog.setAttachmentsCount(attachmentsFound);
            logRepository.save(ingestionLog);
            log.info("[IMAP] Processed message {} with {} attachments", messageId, attachmentsFound);

        } catch (Exception e) {
            log.error("[IMAP] Failed to process message: {}", e.getMessage(), e);
        }
    }

    // No adapter class needed anymore; FileStorageService.storeOriginalBytes handles byte uploads

}
