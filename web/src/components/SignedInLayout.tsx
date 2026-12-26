import { useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { NavLink, Outlet } from 'react-router'
import { activeQuestQuery, isCompleted, suggestionsQuery, type Quest } from '../game/game'
import { Button } from './Button'
import styles from './SignedInLayout.module.css'

/** 메뉴에 있는 화면이 함께 쓰는 아래쪽 메뉴와 퀘스트 완료 알림 */
export function SignedInLayout() {
  const quest = useQuery(activeQuestQuery)
  const suggestions = useQuery(suggestionsQuery)
  const [completed, dismiss] = useCompletedQuest(quest.data)
  // 진행 중인 퀘스트가 있으면 제안을 수락할 수 없으므로 알리지 않는다
  const count = quest.data === null ? (suggestions.data?.length ?? 0) : 0

  return (
    <>
      <div className={styles.page}><Outlet /></div>
      <div className={styles.bottom}>
        <div role="status">
          {completed && (
            <div className={styles.completed}>
              <p><strong>퀘스트 완료, +{completed.rewardXp}XP</strong><br />{completed.title}</p>
              <Button variant="quiet" onClick={dismiss}>닫기</Button>
            </div>
          )}
        </div>
        <nav aria-label="메뉴">
          <NavLink to="/" end>오늘</NavLink>
          <NavLink to="/quests">
            퀘스트
            {count > 0 && <span className={styles.badge} aria-label={`새 제안 ${count}개`}>{count}</span>}
          </NavLink>
          <NavLink to="/weekly">주간</NavLink>
          <NavLink to="/account">내 정보</NavLink>
        </nav>
      </div>
    </>
  )
}

function useCompletedQuest(quest: Quest | null | undefined) {
  const previous = useRef<Quest | null>(null)
  const [completed, setCompleted] = useState<Quest | null>(null)
  useEffect(() => {
    if (quest === undefined) return
    if (isCompleted(previous.current, quest)) setCompleted(previous.current)
    previous.current = quest
  }, [quest])
  return [completed, () => setCompleted(null)] as const
}
