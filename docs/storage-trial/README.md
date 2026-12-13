# Storage-method trial run, 14 Dec 2026

Trial approved by the owner on 14 Dec 2026 (follow-up to jobs j-4xu1citc and j-h7nht8uc). It fills a storage method (냉장 / 냉동 / 실온) for every product in SokSokServer's `shelf_life_data` and only writes a report. No database schema was changed, nothing was written to any database, and no app behaviour changed.

## Result

Of the 1,504,132 products with a shelf life, 795,511 (52.9%) get a storage method and 708,621 (47.1%) stay unfilled.

| Source | Products | Share | 냉장 | 냉동 | 실온 |
|---|---:|---:|---:|---:|---:|
| Stated by the maker | 582,468 | 38.7% | 361,393 | 178,631 | 42,444 |
| &nbsp;&nbsp;in the use-by text | 507,804 | 33.8% | | | |
| &nbsp;&nbsp;in the product name only (냉동 / 냉장) | 74,664 | 5.0% | | | |
| Food-type table | 204,135 | 13.6% | 20,163 | 11,267 | 172,705 |
| &nbsp;&nbsp;hand-checked table (38 types) | 202,919 | | | | |
| &nbsp;&nbsp;type name (아이스크림, 아이스밀크, 샤베트, 빙과, 냉동…) | 1,216 | | | | |
| FoodKeeper (fresh-meat names in 포장육) | 8,908 | 0.6% | 8,908 | | |
| Unfilled | 708,621 | 47.1% | | | |
| &nbsp;&nbsp;of which held back because the registered time contradicts the answer | 12,598 | | | | |

Times the makers state, which a real run would keep per storage:

- 냉장 and 냉동 both: 215,594 (mostly 포장육)
- 냉동 only: 132,016; 냉장 only: 113,972; 실온 only: 41,208
- 실온 with 냉장 and/or 냉동: 1,771
- no time tied to a storage: 999,571

Where several storages are stated the product's storage is 냉장 when listed (then 냉동), the same option `fix_shelf_life.choose()` already uses for `shelf_life_hours`; all of them are kept in `options`. Stated combinations: 냉동+냉장 215,612, 냉동 177,898, 냉장 144,742, 실온 42,444, 냉장+실온 963, 냉동+실온 733, all three 76.

## How each source works

Order: stated, then type, then FoodKeeper; the first that answers wins.

1. **Stated.** The maker's use-by text (`expiration_description`), read by SokSokServer's own parser (`tools/shelf-life/fix_shelf_life.py`, `tagged_durations`, imported read-only), plus "-18℃" (냉동) and "0~10℃" / "10℃ 이하" (냉장). What to do after opening is ignored. If the text is silent, a product name saying 냉동 or 냉장 counts (e.g. 한우샤브샤브(냉동)); the text wins when the two disagree.
2. **Food-type table** (`tools/storage-trial/food_type_storage.csv`). Food types where at least 90% of the products that name one storage name the same one, with 30 or more such products, and no 기타 catch-all types. That gave 40 candidates; I checked each by hand and kept 38. I skipped 체중조절용 조제식품 (only the frozen diet meals name a storage; shakes and bars don't) and 당뇨환자용 식단형 식품 (meal sets are also sold chilled). Food types whose name says frozen (아이스크림 and the like) are 냉동.
3. **FoodKeeper.** The product name is one of the fresh foods in SokSokServer's `tools/shelf-life/fresh_foods.csv` (USDA FoodKeeper), within 포장육 for meat and poultry (also 두부 and 신선편의식품, which the type table answers first). Names that say they are processed (양념, 훈제, 구이, 볶음, …) don't match. Elsewhere the same words name flavours, not fresh food (복숭아 juice, 깐쇼새우, 옛날통닭), and matching them would be wrong.
4. **Time check.** A type or FoodKeeper answer is held back (left unfilled) when the registered time rules it out: 냉장 longer than the food type's chilled limit (90th percentile of its products stated 냉장 only, the limit the server's receipt matching already uses), 냉동 within that limit, or 실온 under 30 days.

## Sample (full sample of 72 rows with the use-by text: `sample-2026-12-14.csv`)

| Product | Food type | Days | Storage | Source | Detail |
|---|---|---:|---|---|---|
| 돈 항정살 (냉장) | 포장육 | 7 | 냉장 | stated | text |
| 화식한우양지(차돌박이)1++(8)등급 | 포장육 | 60 | 냉장 | stated | text |
| 오곡한우잡뼈 | 포장육 | 720 | 냉동 | stated | text |
| 한우샤브샤브(냉동) | 포장육 | 720 | 냉동 | stated | name |
| 국내산 돈삼겹(냉장육) | 포장육 | 25 | 냉장 | stated | name |
| 손맛채움고춧가루 | 고춧가루 | 365 | 실온 | type | table |
| 티파니 콜롬비아 원두 | 커피 | 180 | 실온 | type | table |
| 바닐라빈 젤라또 | 아이스크림 | 365 | 냉동 | type | type name |
| 와이즐렉 마음들인 안심 | 포장육 | 10 | 냉장 | FoodKeeper | 소고기 |
| 등갈비 | 포장육 | 45 | 냉장 | FoodKeeper | 돼지갈비 |
| 건국 카페라떼 마일드 | 커피 | 14 | - | unfilled | held back: type 실온 |
| 미트타임 LA갈비 | 포장육 | 720 | - | unfilled | held back: FoodKeeper 냉장 |
| 목련 | 탁주 | 150 | - | unfilled | held back: type 냉장 |
| 성자동불갈비소스 | 소스 | 180 | - | unfilled | |
| 6년근고려홍삼정노니스틱 | 액상차 | 730 | - | unfilled | |

## Doubtful or conflicting

- **12,598 held back** by the time check: 8,144 FoodKeeper 냉장 answers for 포장육 registered longer than 60 days (almost certainly frozen meat that doesn't say so), 4,117 type 냉장 answers registered too long (sterilised milk, tofu or 막걸리), 186 type 실온 answers under 30 days (chilled cup coffee, fresh soy milk) and 151 type 냉동 answers within the chilled limit (chilled 분쇄가공육제품). They stay unfilled instead of risking a wrong answer.
- **The type table is wrong for some products.** 1,623 stated products disagree with their type's row: 분쇄가공육제품 1,071 (mostly products giving both 냉장 and 냉동), 커피 229 (cup coffees in the fridge), 우유 27 (sterilised, room temperature), 두부 31, 김치 48. With a 90% bar, up to about one silent product in ten of the worst types (커피 8.5%, 분쇄가공육제품 7%, 우유 9%) may get the type's storage wrongly. The 30-day and chilled-limit checks catch the short-lived and long-lived ones, but not all.
- **1,772 texts name room temperature together with cold storage**: 냉장+실온 963, 냉동+실온 733, all three 76. They are usually "실온 유통, 냉장 보관 권장" or season variants. They get 냉장 (or 냉동), which is the safe side, but they are worth a look before a real run.
- **467 product names contradict their text** (e.g. the name says 냉동, the text says 냉장 only). The text wins. 14 names say both 냉동 and 냉장.
- **FoodKeeper picks the right storage but sometimes the wrong food.** 포크등심 and 와이즐렉 마음들인 안심 match 소고기 through the alias 등심 / 안심, though they may be pork. The storage (냉장) is right either way. It would matter only if FoodKeeper's freezer time were borrowed later.
- **Names like 장인어묵(오징어 냉동)** may describe an ingredient, not the product. This is rare.
- **This trial counts more as stated than the earlier study ("a third").** That study did not read product names (74,664 more here) but counted frozen food types as stated (here they count as type).

## What stays unfilled

708,621 products, mostly in types sold more than one way: 소스 113,265, 기타가공품 71,845, 포장육 39,921, 빵류 38,789, 즉석조리식품 33,316, 액상차 29,743, 기타 수산물가공품 29,499, 양념육 25,849, 곡류가공품 24,876, 과자 24,542. For these the app would keep today's behaviour (fridge, receipt line saying 냉동 → freezer) and the user's tap decides.

For information only, not applied: 317,295 of them are registered for no longer than their type's chilled limit, 350,068 for longer, and 41,258 are in types without a limit. A rule by registered time could split them. But a long time can mean frozen or room temperature (a 180-day sauce is usually kept at room temperature), so it would be a guess, and I did not use it.

## Database changes a real run needs (for approval)

All on SokSokServer's production database `servicedb`, table `shelf_life_data`:

1. Back up the table to CSV first, the way `fix_shelf_life.py --apply` does.
2. Add six nullable columns with no default. In PostgreSQL this changes only the catalogue, so the table is not rewritten:

   ```sql
   ALTER TABLE shelf_life_data
     ADD COLUMN storage         varchar(2),   -- 냉장 | 냉동 | 실온; NULL = unknown
     ADD COLUMN storage_options varchar(16),  -- every stated storage, e.g. 냉동+냉장
     ADD COLUMN storage_source  varchar(16),  -- stated | type | foodkeeper
     ADD COLUMN chilled_hours   integer,      -- the maker's 냉장 time, when stated
     ADD COLUMN frozen_hours    integer,      -- the maker's 냉동 time, when stated
     ADD COLUMN room_hours      integer,      -- the maker's 실온 time, when stated
     ADD CONSTRAINT shelf_life_data_storage_chk CHECK (storage IN ('냉장', '냉동', '실온'));
   ```

3. Fill them in one transaction: COPY the script's output into a temporary table, then `UPDATE shelf_life_data s SET storage = t.storage, … FROM t WHERE s.id = t.id`.
   - About 795,500 rows get a storage and about 504,600 get one or more stated times.
   - `shelf_life_hours` and every existing column stay as they are.
4. Undo: `ALTER TABLE shelf_life_data DROP COLUMN storage, DROP COLUMN storage_options, DROP COLUMN storage_source, DROP COLUMN chilled_hours, DROP COLUMN frozen_hours, DROP COLUMN room_hours;`. The new data lives only in these columns, so this restores the table exactly.

Code changes the same run needs, for the reviewed pull request; none of them is a schema change:

- The server runs with `spring.jpa.hibernate.ddl-auto=update`. Adding these fields to `ShelfLifeData.java` alone would create the columns at the next deploy without review, so the `ALTER` above should run first, from the approved script.
- `refresh_registry.py` (the nightly registry update) has to fill the columns for the rows it inserts or updates. Otherwise new products arrive with no storage and a changed text keeps a stale one.
- Move this script into SokSokServer `tools/shelf-life/` with its tests, and point `RegistryStorage.java` and the receipt reply at the stored column instead of re-reading the text.
- Not part of this run: the storage field on saved fridge items (`food_product`) and in the app. That is the second schema change in the earlier plan and comes with the app feature.

## How it was run

- Data: one read-only export of `shelf_life_data` at 08:37 KST on 14 Dec 2026, with `\copy (SELECT id, item_name, food_type, shelf_life_hours, expiration_description, coalesce(shelf_life_source,'') FROM shelf_life_data WHERE shelf_life_hours IS NOT NULL ORDER BY id) TO STDOUT`. It was saved to `build/storage-trial/registry.csv.gz`, which git ignores. There was also one read-only query of the column list.
- Ran `python3 -I tools/storage-trial/storage_trial.py run --registry build/storage-trial/registry.csv.gz --server-repo ../SokSokServer --type-table tools/storage-trial/food_type_storage.csv --out-dir build/storage-trial`, which takes about 30 s. The full per-product result is in `build/storage-trial/assignments.csv.gz` (not committed, 1.5 M rows), and the counts are in `summary-2026-12-14.json`.
- `derive` rebuilds the candidate list behind the type table.
- Tests: `python3 -I tools/storage-trial/test_storage_trial.py` (20 tests).
- No new dependency: Python standard library only, plus SokSokServer's own parser, read and never modified.
