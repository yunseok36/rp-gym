package com.workoutdone.rpgym.game.quest.application;

import com.workoutdone.rpgym.game.quest.domain.repo.QuestSuggestionRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuestSuggestionQueryService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final QuestSuggestionRepository questSuggestionRepository;
    private final Clock clock;

    /**
     * 대기 중이고 만료되지 않은 오늘(KST) 제안을 최신순으로 준다.
     * 어제 제안은 만료 전이라도 뺀다. 퀘스트는 활동 날짜가 끝나면 만료되어 수락해도 할 수 없다.
     */
    @Transactional(readOnly = true)
    public List<QuestSuggestionView> findAcceptable(UUID userId) {
        Instant now = clock.instant();
        return questSuggestionRepository.findPending(userId, now.atZone(KST).toLocalDate(), now).stream()
                .map(QuestSuggestionView::from)
                .toList();
    }
}
