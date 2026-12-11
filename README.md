# 랜덤 탄약 룰렛 (1.20.1 Forge)

Create의 **감자포**가 15초마다 랜덤한 탄으로 바뀌는 모드입니다. 화면 위에 슬롯머신이 내려와 레버, 릴, 당첨 효과음과 함께 결과를 보여줍니다.

## 설치
Minecraft 1.20.1 + Forge 47 + [Create 6.0.x](https://modrinth.com/mod/create) 에서 `dist/`의 jar를 `mods` 폴더에 넣으세요.
멀티플레이는 서버와 클라이언트 모두 필요합니다. 양배추·토마토는 [Farmer's Delight](https://modrinth.com/mod/farmers-delight)가 있을 때만 나옵니다.

## 설정 메뉴
[YetAnotherConfigLib](https://modrinth.com/mod/yacl) (1.20.1 Forge)를 함께 설치하면 모드 목록 → 랜덤 탄약 룰렛 → 설정에서
룰렛 시간, 렌치 확률, 탄약·인챈트 켜기/끄기, 번쩍임, 음량을 바꿀 수 있습니다. 없어도 모드는 작동합니다.

## 인챈트 룰렛 칩
금 주괴 2 + 청금석 2 + 감자 1 (십자 모양) → 2개. 감자포를 가진 채 우클릭하면 힘, 밀어내기, 화염, 약탈, 감자 회수, 다중 발사 중
하나가 붙거나 한 단계 이상 오릅니다. 릴에는 인챈트와 단계별 그림이 돌아갑니다 (`tools/make_icons.py`).

## 탄 수와 자석
룰렛 한 번에 30발이 장전됩니다 (`shotsPerRoll`). 다 쓰면 다음 룰렛까지는 일반 감자포처럼 인벤토리의 탄만 쏩니다.
탄약 회수 자석(철 주괴 6 + 레드스톤 1, U자 모양)을 지니면 감자 회수 인챈트로 떨어진 탄약이 자동으로 날아옵니다.

## 탄약
Create와 다른 모드·데이터팩이 감자포에 등록한 탄이 전부 나옵니다. 수박·호박 **블록** 탄은 맞아도 블록이 설치되지 않습니다.

## 동작
- 감자포를 가지고 있으면 15초마다 룰렛이 돌아갑니다. 탄이 인벤토리에 없어도, 몇 번을 쏴도 됩니다.
- 10% 확률로 감자포 대신 **날카로움 V 렌치**가 나옵니다. 다음 룰렛에서 원래 감자포(인챈트·이름·내구도 유지)로 돌아옵니다.
- 일반 렌치는 영향을 받지 않습니다. 감자포를 안 가지고 있으면 타이머가 멈춥니다.
- 감자포 내구도는 원래대로 닳습니다 (구리 백탱크를 입으면 아낄 수 있습니다).
- 주의: 감자 회수 인챈트는 룰렛으로 받은 탄도 아이템으로 돌려줘서 아이템이 늘어납니다. 원치 않으면 설정에서 끄세요.

## 설정 파일
`config/randomweapon-common.toml`: `intervalSeconds`, `wrenchChance`, `disabledAmmo`, `disabledEnchants`, `freeShotsPlaceBlocks`, `shotsPerRoll`, `magnetRange`.
`config/randomweapon-client.toml`: `screenFlash`, `slotVolume`. 효과음은 `tools/make_sounds.py`로 직접 합성한 것입니다.
