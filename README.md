# 랜덤 탄약 룰렛 (1.20.1 Forge)

Create의 **감자포**가 10초마다 랜덤한 탄으로 바뀌는 모드입니다. 화면 위에 슬롯머신이 내려와 레버, 릴, 당첨 효과음과 함께 결과를 보여줍니다.

## 설치
Minecraft 1.20.1 + Forge 47 + [Create 6.0.x](https://modrinth.com/mod/create) 에서 `dist/`의 jar를 `mods` 폴더에 넣으세요.
멀티플레이는 서버와 클라이언트 모두 필요합니다. 양배추·토마토는 [Farmer's Delight](https://modrinth.com/mod/farmers-delight)가 있을 때만 나옵니다.

## 동작
- 감자포를 가지고 있으면 10초마다 룰렛이 돌아갑니다. 탄이 인벤토리에 없어도, 몇 번을 쏴도 됩니다.
- 10% 확률로 감자포 대신 **날카로움 V 렌치**가 나옵니다. 다음 룰렛에서 원래 감자포(인챈트·이름·내구도 유지)로 돌아옵니다.
- 일반 렌치는 영향을 받지 않습니다. 감자포를 안 가지고 있으면 타이머가 멈춥니다.
- 감자포 내구도는 원래대로 닳습니다 (구리 백탱크를 입으면 아낄 수 있습니다).
- 참고: 감자 회수 인챈트를 붙이면 빗나간 탄이 아이템으로 떨어질 수 있습니다.

## 설정 (`config/randomweapon-common.toml`)
`intervalSeconds`(간격), `wrenchChance`(렌치 확률), `ammo`(탄 목록).

`config/randomweapon-client.toml`: `screenFlash`(번쩍임·흔들림 끄기), `slotVolume`(효과음 크기). 효과음은 `tools/make_sounds.py`로 직접 합성한 것입니다.
