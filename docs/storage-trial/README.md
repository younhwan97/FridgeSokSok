# Storage-method trial run, 14 Dec 2026

Trial approved by the owner on 14 Dec 2026 (follow-up to jobs j-4xu1citc and j-h7nht8uc). It fills a storage method (냉장 / 냉동 / 실온) for every product in SokSokServer's `shelf_life_data` and only writes a report. No database schema was changed, nothing was written to any database, and no app behaviour changed.

Revised the same day after two reviews of PR #15; see "Corrections after review" at the end.

## Result

Of the 1,504,132 products with a shelf life, 795,288 (52.9%) get a storage method and 708,844 (47.1%) stay unfilled.

| Source | Products | Share | 냉장 | 냉동 | 실온 |
|---|---:|---:|---:|---:|---:|
| Stated by the maker | 582,346 | 38.7% | 363,539 | 175,690 | 43,117 |
| &nbsp;&nbsp;in the use-by text | 507,682 | 33.8% | | | |
| &nbsp;&nbsp;in the product name only (냉동 / 냉장) | 74,664 | 5.0% | | | |
| Food-type table | 204,034 | 13.6% | 20,218 | 11,111 | 172,705 |
| &nbsp;&nbsp;hand-checked table (38 types) | 203,839 | | | | |
| &nbsp;&nbsp;type name (샤베트, 빙과, … not their 믹스) | 195 | | | | |
| FoodKeeper (fresh-meat names in 포장육) | 8,908 | 0.6% | 8,908 | | |
| Unfilled | 708,844 | 47.1% | | | |
| &nbsp;&nbsp;of which held back as contradictory or unclear | 12,677 | | | | |

The makers' separate times per storage, which a real run would keep. Each time counts only where every storage the text names got its own time; see "Doubtful":

- 냉장 and 냉동 both: 215,540 (mostly 포장육)
- 냉동 only: 128,723; 냉장 only: 112,093; 실온 only: 41,153
- 실온 with 냉장 and/or 냉동: 1,766
- no usable separate time: 1,004,857

**One storage per product.** It is the storage whose time `fix_shelf_life.choose()` keeps in `shelf_life_hours`: 냉장 when 냉장 has a time, otherwise the storage with the shortest time. For example, 웰빙삼색송편 ("실온1일, 냉동12개월") gets 실온, matching its 1-day `shelf_life_hours`. When the separate times can't be trusted, the product gets 냉장 if the text names it, as long as its registered time is within its food type's chilled limit. Past that limit, the registered time is another storage's, so the product takes the other named storage the time fits: 냉동, else 실온 (1,083 products, see "Doubtful"). Otherwise it is held back: 79 products name 냉동 and 실온 with unclear times. Every stated storage is kept in `options`.

Stated combinations: 냉동+냉장 220,595, 냉동 174,605, 냉장 142,863, 실온 42,389, 냉장+실온 1,025, 냉동+실온 730, all three 139.

**Check against the server.** For 499,275 products with a usable time for their storage:
- 496,689 have that time equal to what `choose()` keeps.
- 2,586 differ and are flagged (see "Doubtful").

## How each source works

Order: stated, then type, then FoodKeeper; the first that answers wins.

1. **Stated: what the maker's use-by text says** (`expiration_description`).
   - The text is read by SokSokServer's own parser (`tools/shelf-life/fix_shelf_life.py`, `tagged_durations` and `choose`, imported read-only).
   - Every storage word in the text counts, plus "-18℃" (냉동) and "0~10℃" / "10℃ 이하" (냉장). What to do after opening (개봉) is left out.
   - That parser ties each time to the nearest storage word before it. So when the text names a storage that got no time, the separate times are dropped and the storages are kept.
   - If the text is silent, a product name saying 냉동 or 냉장 counts (e.g. 한우샤브샤브(냉동)). When the two disagree, the text wins.
2. **Food-type table** (`tools/storage-trial/food_type_storage.csv`). Food types where at least 90% of the products that name one storage name the same one, with 30 or more such products, and no 기타 catch-all types.
   - That gave 40 candidates; I checked each by hand and kept 38.
   - I skipped 체중조절용 조제식품 (only the frozen diet meals name a storage; shakes and bars don't) and 당뇨환자용 식단형 식품 (meal sets are also sold chilled).
   - Food types whose name says frozen (아이스크림, 샤베트, 빙과 …) are 냉동. Their 믹스 types are not: those are liquids or powders.
   - The table is checked first, so 아이스밀크믹스 gets the table's 냉장.
3. **FoodKeeper.** The product name is one of the fresh foods in SokSokServer's `tools/shelf-life/fresh_foods.csv` (USDA FoodKeeper), within 포장육 for meat and poultry. The same applies to 두부 and 신선편의식품, but the type table answers those first.
   - Names that say they are processed (양념, 훈제, 구이, 볶음, …) don't match.
   - Elsewhere the same words name flavours, not fresh food (복숭아 juice, 깐쇼새우, 옛날통닭), and matching them would be wrong.
4. **Time check.** A type or FoodKeeper answer is held back (left unfilled) when the registered time rules it out:
   - 냉장, but longer than the food type's chilled limit. The limit is the 90th percentile of the type's products stated 냉장 only, the one the server's receipt matching already uses.
   - 냉동, but within that limit.
   - 실온, but under 30 days.

## Sample (96 rows, 6 per source and per doubt, with the use-by text: `sample-2026-12-14.csv`; 배즙농축액-60, 웰빙삼색송편 and 한우꼬리반골 are the reviews' examples)

| Product | Food type | Days | Storage | Source | Detail |
|---|---|---:|---|---|---|
| 한우 잡뼈 | 포장육 | 15 | 냉장 (options 냉동+냉장) | stated | text |
| 귤품은소시지(냉동) | 소시지 | 270 | 냉동 | stated | text |
| 배즙농축액-60 | 과.채가공품 | 365 | 냉장 (options 냉동+냉장, times dropped) | stated | text |
| 웰빙삼색송편 | 떡류 | 1 | 실온 (options 냉동+실온) | stated | text |
| 한우꼬리반골 | 포장육 | 720 | 냉동 (options 냉동+냉장, times dropped, past the chilled limit) | stated | text |
| 한우설깃살(좌)/암소/냉장 | 포장육 | 60 | 냉장 | stated | name |
| 선진불고기맛패티2 | 분쇄가공육제품 | 180 | 냉동 | type | table |
| 에티오피아 예가체프 원두 | 커피 | 365 | 실온 | type | table |
| 컨디션 스틱바 그린애플 | 빙과 | 365 | 냉동 | type | type name |
| 조광포크 항정살 | 포장육 | 20 | 냉장 | FoodKeeper | 돼지고기 |
| 살치살 | 포장육 | 10 | 냉장 | FoodKeeper | 소고기 |
| 돈안심 | 포장육 | 720 | - | unfilled | held back: FoodKeeper 냉장 |
| 굿과수 생생 적포도 | 신선편의식품 | 8 | - | unfilled | held back: type 냉장 (limit 7 days) |
| 양갈비 갈비본살 | 포장육 | 360 | - | unfilled | |
| 제주 녹차 임연수살 | 기타 수산물가공품 | 720 | - | unfilled | |

## Doubtful or conflicting

- **12,677 held back**, so they stay unfilled instead of risking a wrong answer:
  - 8,144 FoodKeeper 냉장 answers for 포장육 registered longer than 60 days, almost certainly frozen meat that doesn't say so.
  - 4,117 type 냉장 answers registered too long: sterilised milk, tofu or 막걸리, but also some genuinely chilled products just over the limit (a fresh-cut grape at 8 days against 신선편의식품's 7).
  - 186 type 실온 answers under 30 days (chilled cup coffee, fresh soy milk).
  - 151 type 냉동 answers within the chilled limit (chilled 분쇄가공육제품).
  - 79 texts naming 냉동 and 실온 whose times can't be told apart.
- **5,243 texts whose separate times are unreliable.**
  - They name a storage the parser gave no time to. Examples:
    - "2년(냉동보관)1년(냉장보관)": both times are tied to 냉동.
    - "15일(냉장) 12개월(냉동)": 12개월 is tied to 냉장.
    - A line break before "(냉장보관)", which hides 7일 and ties the freezer's 9개월 to 냉장.
  - Their storages count, but no separate time is kept.
  - The same parser picks today's `shelf_life_hours` for these products, so some of those values are wrong too. The clearest cases are 1,081 of the 1,083 below (the other 2 name storages but no times at all). For the other 4,162, the registered time doesn't show which storage it belongs to. That is worth a server-side look, outside this trial.
- **1,083 products whose text names 냉장 without a time of its own, while their registered time is past the food type's chilled limit.**
  - 990 are 포장육 registered for about two years, e.g. 한우꼬리반골: "75일(-2~10℃, 냉장)/ 24개월(-18℃, 냉동)".
  - The server's parser ties 24개월 to 냉장, so `shelf_life_hours` holds the freezer's two years.
  - They now get the storage that registered time fits: 1,065 get 냉동 (990 포장육, 41 양념육) and 18 get 실온 (mostly 과자 "실온 또는 냉장"). They are flagged `fridge_past_limit`.
  - The maker does give a chilled option (75 days here). Once the server's parser ties times correctly, these become 냉장 with their own chilled time, and their `shelf_life_hours` gets shorter.
- **2,586 products whose `shelf_life_hours` holds another time than their storage's own.** Mostly the text lists variants with no storage word next to one that has one ("14일(일반포장), 45일(진공포장) / 냉동 : 1년" gives 냉동, while `choose()` keeps 14일). The rest are "냉 장" with a space, or a temperature range the server's parser doesn't read. Most look like chilled products with a freezer option, so 냉동 is doubtful here. A real run should use the storage's own time (frozen_hours), not `shelf_life_hours`, when the storage is shown.
- **The type table is wrong for some products.** 1,618 stated products disagree with their type's row:
  - 분쇄가공육제품 1,076 (mostly products giving both 냉장 and 냉동)
  - 커피 230 (cup coffees in the fridge)
  - 김치 45, 두부 31
  - 우유 27 (sterilised, room temperature)

  With a 90% bar, up to about one silent product in ten in the worst types (커피 8.5%, 분쇄가공육제품 7%, 우유 9%) may get the type's storage wrongly. The 30-day and chilled-limit checks catch the short-lived and long-lived ones, but not all.
- **1,973 texts name room temperature together with cold storage** (냉장+실온 1,025, 냉동+실온 730 plus 79 held back, all three 139). They are usually "실온 유통, 냉장 보관 권장" or season variants and are worth a look before a real run.
- **295 product names contradict their text** (e.g. the name says 냉동, the text says 냉장 only). The text wins. 14 names say both 냉동 and 냉장.
- **43 texts where the server's parser ties a time to a word that appears only after 개봉** ("12개월(개봉 후 냉장보관)"). The trial counts them as silent.
- **FoodKeeper picks the right storage but sometimes the wrong food.** 포크등심 matches 소고기 through the alias 등심, though it is pork. The storage (냉장) is right either way. It would matter only if FoodKeeper's freezer time were borrowed later.
- **This trial counts more as stated than the earlier study ("a third").** That study did not read product names (74,664 more here) but counted frozen food types as stated (here they count as type).

## What stays unfilled

708,844 products, mostly in types sold more than one way: 소스 113,291, 기타가공품 71,852, 포장육 39,921, 빵류 38,806, 즉석조리식품 33,317, 액상차 29,747, 기타 수산물가공품 29,500, 양념육 25,849, 곡류가공품 24,876, 과자 24,560. For these the app would keep today's behaviour (fridge, or freezer when the receipt line says 냉동) and the user's tap decides.

For information only, not applied: 315,154 of them are registered for no longer than their type's chilled limit, 352,323 for longer, and 41,367 are in types without a limit. A rule by registered time could split them. But a long time can mean frozen or room temperature (a 180-day sauce is usually kept at room temperature), so it would be a guess, and I did not use it.

## Database changes a real run needs (for approval)

All on SokSokServer's production database, table `shelf_life_data`:

1. Back up the table to CSV first, the way `fix_shelf_life.py --apply` does.
2. Add six nullable columns with no default, and a check on `storage` added `NOT VALID`.
   - In PostgreSQL this only changes the catalogue: the table is not rewritten or scanned, and the exclusive lock lasts a moment.
   - A plain `ADD CONSTRAINT … CHECK` would scan all 1.5 M rows under that lock.

   ```sql
   ALTER TABLE shelf_life_data
     ADD COLUMN storage         varchar(2),   -- 냉장 | 냉동 | 실온; NULL = unknown
     ADD COLUMN storage_options varchar(16),  -- every stated storage, e.g. 냉동+냉장
     ADD COLUMN storage_source  varchar(16),  -- stated | type | foodkeeper
     ADD COLUMN chilled_hours   integer,      -- the maker's 냉장 time, when reliable
     ADD COLUMN frozen_hours    integer,      -- the maker's 냉동 time, when reliable
     ADD COLUMN room_hours      integer,      -- the maker's 실온 time, when reliable
     ADD CONSTRAINT shelf_life_data_storage_chk CHECK (storage IN ('냉장', '냉동', '실온')) NOT VALID;
   ```

3. Fill them in one transaction, outside the nightly registry refresh: COPY the script's output into a temporary table, then `UPDATE shelf_life_data s SET storage = t.storage, … FROM t WHERE s.id = t.id`.
   - About 795,300 rows get a storage and about 499,300 get one or more separate times.
   - `shelf_life_hours` and every existing column stay as they are.
   - The update rewrites those rows, so run `VACUUM ANALYZE shelf_life_data` afterwards.
4. Then `ALTER TABLE shelf_life_data VALIDATE CONSTRAINT shelf_life_data_storage_chk;`. This scans the table, but its lock still lets reads and writes go on.
5. Undo: `ALTER TABLE shelf_life_data DROP COLUMN storage, DROP COLUMN storage_options, DROP COLUMN storage_source, DROP COLUMN chilled_hours, DROP COLUMN frozen_hours, DROP COLUMN room_hours;`. The constraint goes with its column, and the new data lives only in these columns, so this restores the table exactly.

Code changes the same run needs, for the reviewed pull request; none of them is a schema change:

- The server runs with `spring.jpa.hibernate.ddl-auto=update`. Adding these fields to `ShelfLifeData.java` alone would create the columns at the next deploy without review, so the `ALTER` above should run first, from the approved script.
- `refresh_registry.py` (the nightly registry update) has to fill the columns for the rows it inserts or updates. Otherwise new products arrive with no storage and a changed text keeps a stale one.
- Move this script into SokSokServer `tools/shelf-life/` with its tests, and point `RegistryStorage.java` and the receipt reply at the stored column instead of re-reading the text. When a product's storage has its own time, that time is the one to show (see the 2,586 above).
- Not part of this run: the storage field on saved fridge items (`food_product`) and in the app. That is the second schema change in the earlier plan and comes with the app feature.

## How it was run

- Data: one read-only export of `shelf_life_data` at 08:37 KST on 14 Dec 2026, with `\copy (SELECT id, item_name, food_type, shelf_life_hours, expiration_description, coalesce(shelf_life_source,'') FROM shelf_life_data WHERE shelf_life_hours IS NOT NULL ORDER BY id) TO STDOUT`. It was saved to `build/storage-trial/registry.csv.gz`, which git ignores. There was also one read-only query of the column list.
- Ran `python3 -I -B tools/storage-trial/storage_trial.py run --registry build/storage-trial/registry.csv.gz --server-repo ../SokSokServer --type-table tools/storage-trial/food_type_storage.csv --out-dir build/storage-trial`, which takes about 30 s. The full per-product result is in `build/storage-trial/assignments.csv.gz` (not committed, 1.5 M rows), and the counts are in `summary-2026-12-14.json`.
- `derive` rebuilds the candidate list behind the type table.
- Tests: `python3 -I -B tools/storage-trial/test_storage_trial.py --server-repo ../SokSokServer` (32 tests).
- No new dependency: Python standard library only, plus SokSokServer's own parser, read and never modified.

## Corrections after review (PR #15, round 1)

The reviewer found three bugs that put about 6,000 products on the wrong storage or gave them wrong separate times. All three are fixed, each with tests that fail on the first version.

1. **Storages the parser gave no time to were dropped.**
   - Every storage word in the text now counts. When one got no time, the separate times are dropped (5,243 products).
   - Examples: 배즙농축액-60 now gets 냉장 rather than 냉동, and the false "name contradicts text" count fell from 467 to 295.
2. **냉동+실온 took 냉동.** The storage now follows the time `choose()` keeps, so 710 products move from 냉동 to 실온.
3. **The food-type-name rule ran before the table and caught 믹스 types.** The table now comes first and 믹스 types are left out of the name rule.

I also found and fixed two more problems of the same kind:
- A line break could still give a freezer time to 냉장. The stricter time rule above covers this.
- A storage word that appears only after 개봉 counted (43 products).

I added the `shelf_life_is_other_time` check against `choose()`, and the check constraint is now added `NOT VALID`.

Against the first version, 4,260 products have a different storage:
- 냉동 → 냉장: 3,288
- 냉동 → 실온: 710
- now held back or unfilled: 223
- 실온 → 냉장: 39

5,286 have different separate times.

## Corrections after review (PR #15, round 2)

The round-1 fix let a 냉장 picked only because the text names it skip the time check. So 1,083 products got 냉장 next to a registered time past their type's chilled limit, mostly raw meat registered for two years. Those answers now go through the same check as type and FoodKeeper answers:
- 1,065 move to 냉동 and 18 to 실온; none needed holding back.
- They are counted under "Doubtful" and covered by three new tests.

The count columns of `food_type_storage.csv` now come from the corrected reading (e.g. 커피 2,501 stating products, was 2,505). The same 40 types and storages come out, so no decision changed.
