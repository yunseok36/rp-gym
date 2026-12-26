/** 역도 경기 원판의 색(25kg 빨강, 20kg 파랑, 10kg 초록)을 쓴 바벨 그림 */
export function Barbell() {
  return (
    <svg viewBox="0 0 360 200" aria-hidden="true">
      <rect x="-2000" y="188" width="2360" height="12" fill="#1b1a18" />
      <rect x="-2000" y="93" width="2360" height="9" fill="#77736c" />
      <rect x="-2000" y="93" width="2360" height="3" fill="#b9b4aa" />
      <rect x="128" y="86" width="14" height="23" rx="2" fill="#4d4a45" />
      {[
        { x: 142, top: 7, width: 36, color: '#c8202f', shade: '#96141f' },
        { x: 180, top: 7, width: 30, color: '#1f55b5', shade: '#163d84' },
        { x: 212, top: 48, width: 22, color: '#1d8a4e', shade: '#14653a' },
      ].map(({ x, top, width, color, shade }) => {
        const height = (97.5 - top) * 2
        return (
          <g key={x}>
            <rect x={x} y={top} width={width} height={height} rx="6" fill={color} />
            <rect x={x + width * 0.62} y={top} width={width * 0.38} height={height} rx="6" fill={shade} />
          </g>
        )
      })}
      <rect x="236" y="84" width="16" height="27" rx="3" fill="#4d4a45" />
    </svg>
  )
}
