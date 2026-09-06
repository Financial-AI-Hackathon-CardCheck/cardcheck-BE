package com.cardcheck.cardcheck.card.service;

import com.cardcheck.cardcheck.card.client.CodefApiClient;
import com.cardcheck.cardcheck.card.client.CodefRsaUtil;
import com.cardcheck.cardcheck.card.client.dto.CodefAccountCreateRequest;
import com.cardcheck.cardcheck.card.client.dto.CodefAccountCreateResponse;
import com.cardcheck.cardcheck.card.client.dto.CodefAccountItem;
import com.cardcheck.cardcheck.card.client.dto.CodefApprovalListRequest;
import com.cardcheck.cardcheck.card.client.dto.CodefApprovalListResponse;
import com.cardcheck.cardcheck.card.client.dto.CodefCardItem;
import com.cardcheck.cardcheck.card.client.dto.CodefCardListRequest;
import com.cardcheck.cardcheck.card.client.dto.CodefCardListResponse;
import com.cardcheck.cardcheck.card.client.dto.CodefTransactionItem;
import com.cardcheck.cardcheck.card.dto.CardResponse;
import com.cardcheck.cardcheck.card.dto.ConnectCardRequest;
import com.cardcheck.cardcheck.card.dto.ConnectCardResponse;
import com.cardcheck.cardcheck.card.dto.SyncResultResponse;
import com.cardcheck.cardcheck.card.dto.TransactionResponse;
import com.cardcheck.cardcheck.card.entity.Card;
import com.cardcheck.cardcheck.card.entity.Transaction;
import com.cardcheck.cardcheck.card.exception.CardNotFoundException;
import com.cardcheck.cardcheck.card.exception.CodefApiException;
import com.cardcheck.cardcheck.card.repository.CardRepository;
import com.cardcheck.cardcheck.card.repository.TransactionRepository;
import com.cardcheck.cardcheck.benefit.category.CategoryClassificationService;
import com.cardcheck.cardcheck.benefit.category.MerchantInfo;
import com.cardcheck.cardcheck.config.CodefProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CardService {

    private static final String ACCOUNT_CREATE_PATH = "/v1/account/create";
    private static final String CARD_LIST_PATH = "/v1/kr/card/p/account/card-list";
    private static final String APPROVAL_LIST_PATH = "/v1/kr/card/p/account/approval-list";
    private static final String LOGIN_TYPE_ID_PASSWORD = "1";
    private static final String INQUIRY_TYPE_BY_CARD = "0";
    private static final String MEMBER_STORE_INFO_TYPE_INCLUDE = "1";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final CodefApiClient codefApiClient;
    private final CodefProperties codefProperties;
    private final CategoryClassificationService categoryClassificationService;

    /**
     * CODEF 계정 등록(커넥티드아이디 발급) 후, 즉시 보유카드를 조회해서 Card로 저장한다.
     */
    @Transactional
    public ConnectCardResponse connect(Long userId, ConnectCardRequest request) {
        String encryptedPassword = CodefRsaUtil.encrypt(request.password(), codefProperties.publicKey());

        CodefAccountItem accountItem = CodefAccountItem.ofPersonalCard(
                request.organization(), LOGIN_TYPE_ID_PASSWORD, request.loginId(), encryptedPassword);
        CodefAccountCreateRequest accountRequest = CodefAccountCreateRequest.of(accountItem);
        CodefAccountCreateResponse accountResponse =
                codefApiClient.post(ACCOUNT_CREATE_PATH, accountRequest, CodefAccountCreateResponse.class);

        String connectedId = accountResponse.data() != null ? accountResponse.data().connectedId() : null;
        if (connectedId == null || connectedId.isBlank()) {
            throw new CodefApiException("계정 등록 응답에 connectedId가 없습니다.");
        }

        CodefCardListRequest cardListRequest = new CodefCardListRequest(request.organization(), connectedId);
        CodefCardListResponse cardListResponse =
                codefApiClient.post(CARD_LIST_PATH, cardListRequest, CodefCardListResponse.class);

        List<Card> savedCards = cardListResponse.data().stream()
                .map(item -> saveCard(userId, connectedId, request.organization(), item))
                .toList();

        return new ConnectCardResponse(connectedId, savedCards.stream().map(CardResponse::from).toList());
    }

    /**
     * includeHidden이 false(기본)면 숨긴(isActive=false) 카드는 제외하고, true면 전부 반환한다.
     * 숨긴 카드를 다시 보이게 하려면 사용자가 먼저 그 목록을 볼 수 있어야 하므로 includeHidden 옵션을 둔다.
     */
    public List<CardResponse> getCards(Long userId, boolean includeHidden) {
        List<Card> cards = includeHidden
                ? cardRepository.findAllByUserId(userId)
                : cardRepository.findAllByUserIdAndIsActiveTrue(userId);
        return cards.stream()
                .map(CardResponse::from)
                .toList();
    }

    /** 본인 소유 카드만 숨김/다시 보이기 가능(findByIdAndUserId로 소유권 검증, 없으면 CardNotFoundException). */
    @Transactional
    public CardResponse hide(Long userId, Long cardId) {
        Card card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(CardNotFoundException::new);
        card.hide();
        return CardResponse.from(card);
    }

    @Transactional
    public CardResponse show(Long userId, Long cardId) {
        Card card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(CardNotFoundException::new);
        card.show();
        return CardResponse.from(card);
    }

    /**
     * 최근 3개월치 승인내역을 조회해서 아직 저장되지 않은 거래만 추가 저장한다 (approvalNo 기준 중복 방지).
     */
    @Transactional
    public SyncResultResponse sync(Long userId, Long cardId) {
        Card card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(CardNotFoundException::new);

        LocalDate end = LocalDate.now();
        LocalDate start = end.minusMonths(3);

        CodefApprovalListRequest request = new CodefApprovalListRequest(
                card.getOrganization(),
                card.getConnectedId(),
                card.getCardNo(),
                start.format(DATE_FORMATTER),
                end.format(DATE_FORMATTER),
                "0",
                INQUIRY_TYPE_BY_CARD,
                MEMBER_STORE_INFO_TYPE_INCLUDE);

        CodefApprovalListResponse response =
                codefApiClient.post(APPROVAL_LIST_PATH, request, CodefApprovalListResponse.class);

        List<CodefTransactionItem> items = response.data();

        // 아직 저장되지 않은 거래만 모아서, AI 분류 호출을 한 번(내부적으로는 청크 단위)만 수행한다.
        List<CodefTransactionItem> newItems = items.stream()
                .filter(item -> !transactionRepository.existsByCardAndApprovalNo(card, item.approvalNo()))
                .toList();
        List<MerchantInfo> merchantInfos = newItems.stream()
                .map(item -> new MerchantInfo(item.merchantName(), item.merchantType()))
                .toList();
        List<String> categories = categoryClassificationService.classifyMerchants(merchantInfos);

        List<Transaction> toSave = new ArrayList<>();
        for (int i = 0; i < newItems.size(); i++) {
            CodefTransactionItem item = newItems.get(i);
            toSave.add(Transaction.builder()
                    .card(card)
                    .approvalNo(item.approvalNo())
                    .merchantName(item.merchantName())
                    .merchantType(item.merchantType())
                    .category(categories.get(i))
                    .amount(parseAmount(item.usedAmount()))
                    .approvedAt(parseApprovedAt(item.usedDate(), item.usedTime()))
                    .build());
        }
        transactionRepository.saveAll(toSave);

        return new SyncResultResponse(toSave.size(), items.size());
    }

    public List<TransactionResponse> getTransactions(Long userId, Long cardId) {
        Card card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(CardNotFoundException::new);

        return transactionRepository.findAllByCardOrderByApprovedAtDesc(card).stream()
                .map(TransactionResponse::from)
                .toList();
    }

    /**
     * 이미 저장된 모든 Transaction의 category를 merchantName/merchantType 기준으로 AI에게 다시 판단시켜 채운다.
     * 사용자 범위가 아닌 전체 데이터 대상 관리자용 배치 작업이다.
     */
    @Transactional
    public List<Transaction> reclassifyAllTransactions() {
        List<Transaction> transactions = transactionRepository.findAll();
        List<MerchantInfo> merchantInfos = transactions.stream()
                .map(t -> new MerchantInfo(t.getMerchantName(), t.getMerchantType()))
                .toList();
        List<String> categories = categoryClassificationService.classifyMerchants(merchantInfos);

        for (int i = 0; i < transactions.size(); i++) {
            transactions.get(i).updateCategory(categories.get(i));
        }
        return transactions;
    }

    private Card saveCard(Long userId, String connectedId, String organization, CodefCardItem item) {
        return cardRepository.save(Card.builder()
                .userId(userId)
                .connectedId(connectedId)
                .organization(organization)
                .cardName(item.cardName())
                .cardNo(item.cardNo())
                .cardMemberName(item.cardMemberName())
                .build());
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(raw.replace(",", ""));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private LocalDateTime parseApprovedAt(String date, String time) {
        String normalizedTime = (time == null || time.isBlank()) ? "000000" : time;
        try {
            return LocalDateTime.parse(date + normalizedTime, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            return LocalDateTime.now();
        }
    }
}
