import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button } from '../components/Button'
import { Meter } from '../components/Meter'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import {
  TIERS, acceptSuggestion, activeQuestQuery, characterQuery, formatDeadline, refreshGame, rejectSuggestion, suggestionsQuery,
  type Character, type Quest, type Suggestion,
} from '../game/game'
import styles from './QuestPage.module.css'

export function QuestPage() {
  const character = useQuery(characterQuery)
  const quest = useQuery(activeQuestQuery)
  const suggestions = useQuery(suggestionsQuery)

  return (
    <Page title="퀘스트" action={null}>
      <section aria-label="내 캐릭터">
        <QueryView query={character}>{(data) => <CharacterView character={data} />}</QueryView>
      </section>
      <section className={styles.section}>
        <h2>진행 중인 퀘스트</h2>
        <QueryView query={quest}>
          {(data) => (data ? <ActiveQuest quest={data} /> : <p>진행 중인 퀘스트가 없습니다.</p>)}
        </QueryView>
      </section>
      <section className={styles.section}>
        <h2>받은 제안</h2>
        <QueryView query={suggestions}>{(data) => <Suggestions suggestions={data} hasQuest={!!quest.data} />}</QueryView>
      </section>
    </Page>
  )
}

function CharacterView({ character: c }: { character: Character }) {
  return (
    <div className={styles.character}>
      <p><strong>레벨 {c.level}</strong> {TIERS[c.tier]}</p>
      <div className={styles.xp} role="progressbar" aria-label="다음 레벨까지" aria-valuenow={c.progressPercent} aria-valuemin={0} aria-valuemax={100}>
        <div style={{ width: `${c.progressPercent}%` }} />
      </div>
      <p>다음 레벨까지 {c.xpForNextLevel - c.currentLevelXp}XP</p>
    </div>
  )
}

function ActiveQuest({ quest: q }: { quest: Quest }) {
  return (
    <>
      <p className={styles.title}>{q.title}</p>
      <Meter metric={q.metric} value={q.currentValue} target={q.targetValue} rate={Math.min(100, Math.floor((q.currentValue / q.targetValue) * 100))} />
      <p className={styles.note}>{formatDeadline(q.expiredAt)}까지 끝내면 {q.rewardXp}XP를 받습니다. 수락한 뒤의 운동만 셉니다.</p>
    </>
  )
}

function Suggestions({ suggestions, hasQuest }: { suggestions: Suggestion[]; hasQuest: boolean }) {
  const client = useQueryClient()
  const decide = useMutation({
    mutationFn: ({ id, accept }: { id: string; accept: boolean }) =>
      accept ? acceptSuggestion(client, id) : rejectSuggestion(id),
    // 만료됐거나 다른 곳에서 이미 처리한 제안일 수 있으므로 실패해도 목록을 새로 불러온다
    onSettled: () => refreshGame(client),
  })

  return (
    <>
      {decide.isError && <p role="alert">{decide.error.message}</p>}
      {suggestions.length === 0 && <p>지금 받은 제안이 없습니다. 운동을 입력하면 부족한 활동에 맞춰 제안합니다.</p>}
      {suggestions.length > 0 && hasQuest && <p>진행 중인 퀘스트를 끝내면 수락할 수 있습니다.</p>}
      <ul className={styles.suggestions}>
        {suggestions.map((s) => (
          <li key={s.suggestionId} aria-label={s.title}>
            <p className={styles.title}>{s.title}</p>
            <p className={styles.note}>{formatDeadline(s.expiresAt)}까지 수락할 수 있습니다.</p>
            <div className={styles.actions}>
              {!hasQuest && <Button disabled={decide.isPending} onClick={() => decide.mutate({ id: s.suggestionId, accept: true })}>수락</Button>}
              <Button variant="quiet" disabled={decide.isPending} onClick={() => decide.mutate({ id: s.suggestionId, accept: false })}>거절</Button>
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}
