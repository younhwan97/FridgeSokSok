"""Tests for storage_trial.py.

python3 -I tools/storage-trial/test_storage_trial.py [--server-repo ../SokSokServer]

Needs a SokSokServer checkout (default: next to this repository) for the use-by text
parser the trial reuses.
"""
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import storage_trial as st  # noqa: E402

SERVER = Path(sys.argv[sys.argv.index("--server-repo") + 1]) if "--server-repo" in sys.argv \
    else HERE.parents[2] / "SokSokServer"
TAGGED = st.load_tagged_durations(SERVER)
from fix_shelf_life import choose  # noqa: E402  (importable once the path above is set)

FRESH = [
    {"group": "meat", "item_name": "돼지고기", "aliases": "삼겹살|목살|한돈", "storage": "fridge", "match": "close"},
    {"group": "poultry", "item_name": "닭", "aliases": "생닭|통닭", "storage": "fridge", "match": "exact"},
    {"group": "vegetable", "item_name": "감자", "aliases": "", "storage": "pantry", "match": "exact"},
    {"group": "fruit", "item_name": "감", "aliases": "단감", "storage": "fridge", "match": "none"},
]
FK = st.FoodKeeper(FRESH)
TYPES = {"커피": st.ROOM, "두부": st.FRIDGE, "아이스밀크": st.FREEZER, "아이스밀크믹스": st.FRIDGE,
         "분쇄가공육제품": (st.FRIDGE, st.FREEZER), "포장육": (st.FRIDGE, st.FREEZER),
         "김치": (st.FRIDGE, st.FRIDGE)}
LIMITS = {"두부": 23 * 24, "포장육": 60 * 24, "분쇄가공육제품": 30 * 24, "과자": 180 * 24, "김치": 180 * 24,
          "떡류": 90 * 24, "아이스밀크": 30 * 24}
DAY = 24


def assign(name, ft, days, desc):
    return st.assign(1, name, ft, days * DAY, desc, TAGGED, TYPES, FK, LIMITS)


class StatedTest(unittest.TestCase):
    def test_storage_word_in_text(self):
        a = assign("만두", "만두", 365, "제조일로부터 12개월(-18℃ 이하 냉동보관)")
        self.assertEqual((a["storage"], a["source"], a["detail"]), (st.FREEZER, "stated", "text"))

    def test_temperature_alone_names_the_storage(self):
        self.assertEqual(assign("x", "소스", 30, "0~10℃에서 30일")["storage"], st.FRIDGE)
        self.assertEqual(assign("x", "소스", 365, "-18℃ 이하에서 1년")["storage"], st.FREEZER)

    def test_minus_ten_is_not_the_fridge_range(self):
        self.assertIsNone(st.CHILLED_TEMP.search("-10℃ 이하"))

    def test_after_opening_storage_is_ignored(self):
        a = assign("x", "소스", 365, "제조일로부터 12개월, 개봉 후 냉장보관")
        self.assertEqual(a["source"], "unfilled")

    def test_two_storages_keep_both_times_and_the_fridge_leads(self):
        a = assign("삼겹살", "포장육", 10, "냉장 10일, 냉동 6개월")
        self.assertEqual((a["storage"], a["options"]), (st.FRIDGE, "냉동+냉장"))
        self.assertEqual((a["times"][st.FRIDGE], a["times"][st.FREEZER]), ([240.0], [4320.0]))

    def test_sangon_counts_as_room(self):
        self.assertEqual(assign("x", "소스", 365, "상온 12개월")["storage"], st.ROOM)

    def test_name_says_frozen(self):
        a = assign("냉동 삼겹살", "포장육", 365, "제조일로부터 12개월")
        self.assertEqual((a["storage"], a["detail"]), (st.FREEZER, "name"))

    def test_name_against_text_is_flagged_and_text_wins(self):
        a = assign("냉동 삼겹살", "포장육", 10, "냉장 10일")
        self.assertEqual(a["storage"], st.FRIDGE)
        self.assertIn("name_vs_text", a["flags"])

    def test_every_storage_named_counts_when_the_parser_ties_two_times_to_one(self):
        # The parser ties both times to 냉동 (the nearest word before each), so 냉장 got none.
        a = assign("배즙농축액-60", "과.채가공품", 365, "제조일로부터 2년(냉동보관)1년(냉장보관)")
        self.assertEqual((a["storage"], a["options"]), (st.FRIDGE, "냉동+냉장"))
        self.assertEqual(a["times"], {})
        self.assertIn("times_unclear", a["flags"])

    def test_a_storage_named_without_a_time_drops_the_separate_times(self):
        a = assign("돈등심[냉동]", "포장육", 10,
                   "냉장 : -2~10℃ 냉장보관(10일이내섭취)냉동 : -18℃ 이하 냉동보관")
        self.assertEqual((a["storage"], a["options"]), (st.FRIDGE, "냉동+냉장"))
        self.assertEqual(a["times"], {})
        self.assertNotIn("name_vs_text", a["flags"])

    def test_a_time_hidden_by_a_line_break_does_not_become_the_fridge_time(self):
        a = assign("당면김말이", "기타가공품", 270,
                   "제조일로부터 7일\n(0℃~10℃이하 냉장보관) 제조일로부터 9개월 (-18℃이하 냉동보관)")
        self.assertEqual((a["storage"], a["options"], a["times"]), (st.FRIDGE, "냉동+냉장", {}))
        self.assertIn("times_unclear", a["flags"])

    def test_fridge_without_its_own_time_past_the_chilled_limit_takes_the_freezer(self):
        # The server's parser ties 24개월 to 냉장, so shelf_life_hours holds the freezer's two years.
        desc = "2년(냉동보관)1년(냉장보관)"  # both times are tied to 냉동
        a = assign("한우꼬리반골", "포장육", 730, desc)
        self.assertEqual((a["storage"], a["options"], a["source"]), (st.FREEZER, "냉동+냉장", "stated"))
        self.assertIn("times_unclear", a["flags"])
        self.assertIn("fridge_past_limit", a["flags"])
        within = assign("한우꼬리반골", "포장육", 60, desc)
        self.assertEqual(within["storage"], st.FRIDGE)
        self.assertNotIn("fridge_past_limit", within["flags"])

    def test_fridge_or_room_past_the_chilled_limit_takes_room(self):
        a = assign("유기농제주녹차과자", "과자", 360,
                   "제조일로부터 12개월(실온 또는 냉장으로 직사광선을 피하여 서늘한 곳에 보관)")
        self.assertEqual(a["storage"], st.ROOM)
        self.assertIn("fridge_past_limit", a["flags"])

    def test_fridge_past_the_limit_is_held_back_when_nothing_else_fits(self):
        # Past 신선편의식품's 7 days but under 30, so neither 냉장 nor 실온 fits the registered time.
        a = st.assign(1, "x", "신선편의식품", 10 * DAY, "제조일로부터 10일(실온 또는 냉장보관)", TAGGED, TYPES, FK,
                      {"신선편의식품": 7 * DAY})
        self.assertEqual((a["storage"], a["source"]), ("", "unfilled"))
        self.assertIn("fridge_past_limit", a["flags"])

    def test_frozen_and_room_follow_the_time_choose_keeps(self):
        desc = "제조일로부터 실온1일,냉동12개월"
        a = assign("웰빙삼색송편", "떡류", 1, desc)
        self.assertEqual((a["storage"], a["options"]), (st.ROOM, "냉동+실온"))
        self.assertEqual(choose(desc), min(a["times"][a["storage"]]))

    def test_frozen_and_room_without_clear_times_are_held_back(self):
        # One time for both storages: nothing says which one the product is sold in.
        a = assign("x", "떡류", 365, "제조일로부터 1년(실온, 냉동)")
        self.assertEqual((a["storage"], a["source"]), ("", "unfilled"))
        self.assertEqual(a["detail"], "held back: stated 냉동+실온, times unclear")

    def test_a_shorter_time_without_storage_is_flagged(self):
        a = assign("선맛꼬치", "어묵", 10, "유탕제품10일,살균제품15일,냉동제품3개월")
        self.assertEqual((a["storage"], a["times"]), (st.FREEZER, {st.FREEZER: [2160.0]}))
        self.assertIn("shelf_life_is_other_time", a["flags"])
        self.assertNotIn("shelf_life_is_other_time", assign("x", "어묵", 90, "냉동 3개월")["flags"])

    def test_a_temperature_the_server_does_not_read_is_flagged(self):
        a = assign("녹두앙금", "두류가공품", 10, "제조일로부터 상온에서10일 0℃~10℃30일 -5℃이하1년")
        self.assertEqual(a["storage"], st.FRIDGE)
        self.assertIn("shelf_life_is_other_time", a["flags"])

    def test_word_only_after_opening_is_not_a_stated_storage(self):
        a = assign("x", "소스", 365, "제조일로부터 12개월(개봉 후 냉장보관)")
        self.assertEqual(a["source"], "unfilled")
        self.assertIn("after_opening_word", a["flags"])

    def test_stated_beats_the_type_table(self):
        a = assign("멸균 두부", "두부", 180, "실온 6개월")
        self.assertEqual((a["storage"], a["source"]), (st.ROOM, "stated"))


class TypeTableTest(unittest.TestCase):
    def test_type_fills_a_silent_product(self):
        a = assign("원두", "커피", 365, "제조일로부터 12개월")
        self.assertEqual((a["storage"], a["source"]), (st.ROOM, "type"))

    def test_room_under_thirty_days_is_held_back(self):
        a = assign("컵커피", "커피", 14, "제조일로부터 14일")
        self.assertEqual(a["source"], "unfilled")
        self.assertIn("held_back", a["flags"])

    def test_fridge_beyond_the_chilled_limit_is_held_back(self):
        self.assertEqual(assign("두부", "두부", 14, "14일")["source"], "type")
        # Named 두부, not 멸균두부 as before: 멸균 in a name is now read as 실온.
        self.assertEqual(assign("두부", "두부", 180, "180일")["source"], "unfilled")

    def test_freezer_within_the_chilled_limit_is_held_back(self):
        # 아이스밀크, not 분쇄가공육제품 as before: that type is now split by registered time.
        self.assertEqual(assign("빙수", "아이스밀크", 365, "12개월")["storage"], st.FREEZER)
        self.assertEqual(assign("빙수", "아이스밀크", 20, "20일")["source"], "unfilled")

    def test_frozen_type_name(self):
        a = assign("콘", "아이스크림", 730, "")
        self.assertEqual((a["storage"], a["detail"]), (st.FREEZER, "type name"))
        self.assertEqual(assign("콘", "비유지방아이스크림", 730, "")["storage"], st.FREEZER)

    def test_mix_types_are_not_frozen_by_name(self):
        a = assign("소프트믹스", "아이스밀크믹스", 30, "제조일로부터 30일")
        self.assertEqual((a["storage"], a["detail"]), (st.FRIDGE, "table"))
        self.assertEqual(assign("x", "아이스크림믹스", 365, "")["source"], "unfilled")
        self.assertEqual(assign("x", "샤베트믹스", 365, "")["source"], "unfilled")


def assign(name, ft, days, desc, types=None):
    return st.assign(1, name, ft, days * DAY, desc, TAGGED, TYPES if types is None else types, FK, LIMITS)


NO_MEAT_ROW = {k: v for k, v in TYPES.items() if k != "포장육"}  # FoodKeeper answers after the table


class FoodKeeperTest(unittest.TestCase):
    def test_fresh_meat_name_in_packaged_meat(self):
        a = assign("한돈 두꺼운삼겹살 500g", "포장육", 10, "제조일로부터 10일", NO_MEAT_ROW)
        self.assertEqual((a["storage"], a["source"], a["detail"]), (st.FRIDGE, "foodkeeper", "돼지고기"))

    def test_other_food_types_do_not_match(self):
        self.assertEqual(assign("한돈 삼겹살", "양념육", 10, "10일")["source"], "unfilled")

    def test_processed_names_do_not_match(self):
        self.assertEqual(assign("양념 삼겹살", "포장육", 10, "10일", NO_MEAT_ROW)["source"], "unfilled")

    def test_one_letter_names_must_be_the_whole_name(self):
        self.assertEqual(FK.match("통닭", "포장육"), (st.FRIDGE, "닭"))
        self.assertIsNone(FK.match("옛날닭", "포장육"))

    def test_rows_without_a_source_are_not_used(self):
        self.assertIsNone(FK.match("단감", "신선편의식품"))

    def test_long_registered_time_holds_the_fridge_back(self):
        # Without a table row for 포장육 (it has one now), FoodKeeper is still time-checked.
        a = st.assign(1, "오성포크목살", "포장육", 270 * DAY, "제조일로부터 270일", TAGGED, {}, FK, LIMITS)
        self.assertEqual((a["source"], a["detail"]), ("unfilled", "held back: foodkeeper 냉장"))

class ReviewRound3Test(unittest.TestCase):
    """Cases from the full review of the trial output (README, round 3)."""

    def test_meat_types_split_by_registered_time(self):
        # 포장육: 94% of stating products within 60 days are 냉장, 99.96% past 90 days 냉동.
        a = assign("한우 아롱사태", "포장육", 720, "제조일로부터 24개월")
        self.assertEqual((a["storage"], a["source"], a["detail"]),
                         (st.FREEZER, "type", "table, past the chilled limit"))
        self.assertEqual(assign("양갈비", "포장육", 20, "20일")["storage"], st.FRIDGE)
        self.assertEqual(assign("동그랑땡", "분쇄가공육제품", 10, "10일")["storage"], st.FRIDGE)
        self.assertEqual(assign("떡갈비", "분쇄가공육제품", 365, "12개월")["storage"], st.FREEZER)

    def test_split_type_between_the_limit_and_its_margin_is_held_back(self):
        a = assign("한우 채끝", "포장육", 75, "제조일로부터 75일")  # 60 < 75 <= 90: mixed band
        self.assertEqual((a["storage"], a["detail"]), ("", "held back: type 냉장"))

    def test_chilled_only_type_just_past_the_limit_stays_chilled(self):
        self.assertEqual(assign("연두부", "두부", 30, "30일")["storage"], st.FRIDGE)  # 23 < 30 <= 34.5
        self.assertEqual(assign("두부", "두부", 40, "40일")["source"], "unfilled")

    def test_kimchi_past_the_limit_stays_chilled(self):
        a = assign("묵은지", "김치", 365, "제조일로부터 12개월")
        self.assertEqual((a["storage"], a["detail"]), (st.FRIDGE, "table, past the chilled limit"))

    def test_fridge_ranges_from_minus_two(self):
        for desc in ("제조일로부터 30일(-2~10℃)", "-2℃~5℃에서 제조일로부터 10일", "0~4℃ 보관 10일", "5℃ 이하 10일"):
            self.assertEqual(st.stated_in_text(desc, TAGGED)[1], {st.FRIDGE}, desc)
        self.assertIsNone(st.CHILLED_TEMP.search("-18℃~-5℃"))
        self.assertIsNone(st.CHILLED_TEMP.search("1~35℃"))

    def test_fridge_range_gives_the_chilled_time_back(self):
        # Was 냉동 through fridge_past_limit; with -2~10℃ read, 75일 is 냉장's own time.
        a = assign("한우꼬리반골", "포장육", 720, "75일(-2~10℃, 냉장)/ 24개월(-18℃, 냉동)")
        self.assertEqual((a["storage"], a["times"][st.FRIDGE], a["times"][st.FREEZER]),
                         (st.FRIDGE, [1800.0], [17280.0]))
        self.assertIn("shelf_life_is_other_time", a["flags"])

    def test_lost_minus_sign_and_room_range(self):
        self.assertEqual(assign("소막창구이", "소스", 360, "제조일로부터 ？18℃이하 보관시 12개월")["storage"],
                         st.FREEZER)
        self.assertEqual(assign("초코우유", "소스", 240, "제조일로부터 8개월 (1~35℃)")["storage"], st.ROOM)

    def test_cool_dry_place_is_room_only_without_a_storage_word(self):
        a = assign("쌀조청", "물엿", 730, "제조일로부터2년(서늘하고 건냉한곳에 보관)")
        self.assertEqual((a["storage"], a["source"]), (st.ROOM, "stated"))
        b = assign("x", "소스", 30, "30일(직사광선을 피해 서늘한 곳에 냉장보관)")
        self.assertEqual((b["storage"], b["options"]), (st.FRIDGE, "냉장"))
        c = assign("x", "소스", 360, "12개월(개봉 후 서늘한 곳에 보관)")
        self.assertEqual(c["source"], "unfilled")

    def test_unlabelled_chilled_time_next_to_a_freezer_time(self):
        a = assign("가브리", "포장육", 10, "비닐포장 제조일로부터 10일, 진공포장 45일, 냉동제품 제조일로부터 24개월")
        self.assertEqual((a["storage"], a["options"]), (st.FRIDGE, "냉동+냉장"))
        self.assertIn("unlabelled_chilled_time", a["flags"])
        # Outside the chilled-or-frozen types the unlabelled time may be 실온: left as it was.
        b = assign("송편", "떡류", 3, "제조일로부터 3일, 냉동 6개월")
        self.assertEqual(b["storage"], st.FREEZER)
        self.assertIn("shelf_life_is_other_time", b["flags"])

    def test_name_against_the_registered_time_is_held_back(self):
        a = assign("한우우족(냉장)", "포장육", 720, "24개월")
        self.assertEqual((a["storage"], a["detail"]), ("", "held back: name 냉장"))
        self.assertEqual(assign("우육등심(냉동)", "포장육", 15, "제조일부터 15일")["source"], "unfilled")
        self.assertEqual(assign("한우설깃살/냉장", "포장육", 60, "60일")["storage"], st.FRIDGE)
        self.assertEqual(assign("한우샤브샤브(냉동)", "포장육", 365, "12개월")["storage"], st.FREEZER)
        # 과자's chilled limit here is 180 days; a frozen name at 90 days is not doubted.
        self.assertEqual(assign("냉동 쿠키반죽", "과자", 90, "3개월")["storage"], st.FREEZER)

    def test_fridge_as_an_appliance_is_not_a_storage(self):
        a = assign("냉장고 속 작은텃밭 석류즙", "소스", 1080, "제조일로부터 36개월")
        self.assertEqual(a["source"], "unfilled")
        self.assertEqual(st.stated_in_name("냉동 고등어"), {st.FREEZER})

    def test_sterilised_name_is_room(self):
        a = assign("멸균우유", "우유", 90, "제조일로부터 90일")
        self.assertEqual((a["storage"], a["source"], a["detail"]), (st.ROOM, "stated", "name"))

    def test_frozen_and_room_with_two_times_take_room_for_the_shorter(self):
        a = assign("호박 보양떡", "떡류", 30, "제조가공일부터 180일(냉동) 30일(실온)")
        self.assertEqual((a["storage"], a["options"]), (st.ROOM, "냉동+실온"))
        self.assertIn("room_is_shorter_time", a["flags"])

    def test_equal_frozen_and_room_times_take_room(self):
        self.assertEqual(assign("쿠키", "과자", 90, "냉동 3개월, 실온 3개월")["storage"], st.ROOM)


class FrozenShorterTest(unittest.TestCase):
    """Freezing never shortens a time, so a freezer time shorter than the fridge time is
    a wrong tie by the server's parser (or a slip in the text), not a separate time."""

    def test_time_before_the_freezer_word_is_not_the_freezer_time(self):
        # "비닐포장시 10일 냉동 24개월": with no word before it in its clause, 10일 is tied to
        # the 냉동 that follows, so the freezer looked like 10 days against the fridge's 15.
        desc = ("냉장: 진공포장시:제조일로부터60일, 가스치환포장시:제조일로부터15일, "
                "비닐(벌크)포장시:제조일로부터10일 냉동:제조일로부터24개월")
        a = assign("유우차돌박이", "포장육", 15, desc)
        self.assertEqual((a["storage"], a["options"], a["times"]), (st.FRIDGE, "냉동+냉장", {}))
        self.assertIn("frozen_shorter_than_chilled", a["flags"])

    def test_past_the_chilled_limit_it_takes_the_freezer(self):
        desc = ("냉장: 진공포장시:제조일로부터60일, 가스치환포장시:제조일로부터15일, "
                "비닐(벌크)포장시:제조일로부터10일 냉동:제조일로부터24개월")
        a = assign("x", "포장육", 720, desc)
        self.assertEqual(a["storage"], st.FREEZER)
        self.assertIn("fridge_past_limit", a["flags"])

    def test_a_registered_time_shorter_than_the_longest_stays_chilled(self):
        # "." does not end a clause, so 9개월 is tied to 냉장 and the times are dropped. The
        # registered 14 days are past 만두's 11-day limit, but the text lists a longer time,
        # which is the freezer's, so the 14 days are not: they stay 냉장.
        limits = dict(LIMITS, 만두=11 * DAY, 양념육=30 * DAY)
        a = st.assign(1, "초원고기손만두", "만두", 14 * DAY,
                      "제조일로부터 14일(냉장보관). 제조일로부터 9개월(냉동보관)", TAGGED, TYPES, FK, limits)
        self.assertEqual((a["storage"], a["source"]), (st.FRIDGE, "stated"))
        self.assertIn("chilled_time_past_limit", a["flags"])
        self.assertNotIn("fridge_past_limit", a["flags"])
        b = st.assign(1, "서울식소불고기", "양념육", 45 * DAY,
                      "제조일로부터 냉장-진공포장:45일, 산소,밀봉포장:15일 냉동:1년", TAGGED, TYPES, FK, limits)
        self.assertEqual(b["storage"], st.FRIDGE)
        self.assertIn("frozen_shorter_than_chilled", b["flags"])

    def test_a_short_time_tied_to_the_only_storage_word_is_not_the_freezer_time(self):
        # Only 냉동 is named, so the parser ties the unlabelled 15일 and 45일 to it as well.
        desc = "제조일로부터 24개월(냉동), 제조일로부터 15일(일반), 제조일로부터 45일(진공)"
        a = assign("x", "포장육", 15, desc)
        self.assertEqual((a["storage"], a["options"], a["times"]), (st.FRIDGE, "냉동+냉장", {}))
        self.assertIn("frozen_time_too_short", a["flags"])
        self.assertIn("unlabelled_chilled_time", a["flags"])
        # Outside the types sold only chilled or frozen it stays 냉동, flagged.
        b = assign("x", "떡류", 3, "3일(냉동 12개월)")
        self.assertEqual((b["storage"], b["times"]), (st.FREEZER, {}))
        self.assertIn("frozen_time_too_short", b["flags"])

    def test_a_longer_freezer_time_is_kept(self):
        a = assign("x", "포장육", 10, "냉장 10일, 냉동 24개월")
        self.assertEqual(a["times"], {st.FRIDGE: [240.0], st.FREEZER: [17280.0]})
        self.assertNotIn("frozen_shorter_than_chilled", a["flags"])

class ReviewOfRound3Test(unittest.TestCase):
    """Findings of the independent review of round 3 (README, round 5)."""

    def test_room_temperature_in_a_name_is_room(self):
        a = assign("상온 튀김어묵", "어묵", 450, "제조일로부터 15개월")
        self.assertEqual((a["storage"], a["source"], a["detail"]), (st.ROOM, "stated", "name"))
        self.assertEqual(assign("저당 실온 닭가슴살", "햄", 300, "10개월")["storage"], st.ROOM)

    def test_room_in_a_name_is_not_held_back_for_a_short_time(self):
        self.assertEqual(assign("송편세트(상온)", "떡류", 2, "제조일로부터2일")["storage"], st.ROOM)
        # 멸균 is not the maker's storage word, so its time is still checked.
        self.assertEqual(assign("멸균 두유", "소스", 7, "7일")["source"], "unfilled")

    def test_name_with_frozen_and_room_is_held_back(self):
        a = assign("찹쌀떡(냉동/실온)", "떡류", 30, "30일")
        self.assertEqual((a["storage"], a["source"], a["detail"]), ("", "unfilled", "held back: name 냉동+실온"))

    def test_text_still_wins_over_a_room_name(self):
        a = assign("실온 닭가슴살", "햄", 30, "제조일로부터 30일(냉장보관)")
        self.assertEqual(a["storage"], st.FRIDGE)
        self.assertIn("name_vs_text", a["flags"])

    def test_jerky_is_kept_out_of_the_split_rows_freezer(self):
        a = assign("한우 육포", "분쇄가공육제품", 360, "제조일로부터 12개월")
        self.assertEqual((a["storage"], a["detail"]), ("", "held back: type 냉동, dried meat name"))
        self.assertIn("dried_meat_name", a["flags"])
        self.assertEqual(assign("비프져키", "분쇄가공육제품", 360, "12개월")["source"], "unfilled")
        # A stated storage is untouched, and so is the chilled band.
        self.assertEqual(assign("한우 육포", "분쇄가공육제품", 360, "실온 12개월")["storage"], st.ROOM)
        self.assertEqual(assign("촉촉 육포", "분쇄가공육제품", 20, "20일")["storage"], st.FRIDGE)

    def test_packaged_meat_is_not_jerky(self):
        # "포장육포함" would match 육포 only through the type's own word 포장육.
        self.assertFalse(st.is_dried_meat("한돈 포장육 포함 세트"))
        self.assertEqual(assign("한돈 포장육 포함 세트", "포장육", 720, "24개월")["storage"], st.FREEZER)

    def test_chilled_mackerel_is_not_a_fridge(self):
        self.assertEqual(st.stated_in_name("냉장고등어"), {st.FRIDGE})
        self.assertEqual(st.stated_in_name("냉장 고추장 돼지불고기"), {st.FRIDGE})
        self.assertEqual(st.stated_in_name("시골냉장고 사과 뻥튀기"), set())
        self.assertEqual(st.stated_in_name("냉장고 속 작은텃밭 석류즙"), set())

    def test_fifteen_to_twenty_five_degrees_is_room(self):
        a = assign("도시락", "소스", 0, "제조일로부터 (상온15℃ ~ 25℃) 8시간")
        self.assertEqual(a["storage"], st.ROOM)
        self.assertEqual(st.stated_in_text("15~25℃에서 6개월", TAGGED)[1], {st.ROOM})

    def test_committed_table_has_the_split_rows(self):
        table = st.load_type_table(HERE / "food_type_storage.csv")
        split = {ft for ft, row in table.items() if row == (st.FRIDGE, st.FREEZER)}
        self.assertEqual(split, {"포장육", "양념육", "분쇄가공육제품", "어묵", "간편조리세트", "만두",
                                 "식육함유가공품", "햄", "소시지", "치즈", "갈비가공품", "베이컨류"})
        self.assertEqual(table["김치"], (st.FRIDGE, st.FRIDGE))
        self.assertEqual(table["커피"], (st.ROOM, ""))
        self.assertNotIn("즉석조리식품", table)  # decision: skip
        limits = {"포장육": 60 * DAY}
        a = st.assign(1, "한우 아롱사태", "포장육", 720 * DAY, "24개월", TAGGED, table, FK, limits)
        self.assertEqual(a["storage"], st.FREEZER)


if __name__ == "__main__":
    unittest.main(argv=[sys.argv[0]])
