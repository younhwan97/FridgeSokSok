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
TYPES = {"커피": st.ROOM, "두부": st.FRIDGE, "분쇄가공육제품": st.FREEZER, "아이스밀크믹스": st.FRIDGE}
LIMITS = {"두부": 23 * 24, "포장육": 60 * 24, "분쇄가공육제품": 30 * 24, "과자": 180 * 24}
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
        desc = "75일(-2~10℃, 냉장)/ 24개월(-18℃, 냉동)"
        a = assign("한우꼬리반골", "포장육", 720, desc)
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
        a = assign("x", "떡류", 365, "제조일로부터 2년(냉동보관)1년(실온보관)")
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
        self.assertEqual(assign("멸균두부", "두부", 180, "180일")["source"], "unfilled")

    def test_freezer_within_the_chilled_limit_is_held_back(self):
        self.assertEqual(assign("떡갈비", "분쇄가공육제품", 365, "12개월")["storage"], st.FREEZER)
        self.assertEqual(assign("떡갈비", "분쇄가공육제품", 20, "20일")["source"], "unfilled")

    def test_frozen_type_name(self):
        a = assign("콘", "아이스크림", 730, "")
        self.assertEqual((a["storage"], a["detail"]), (st.FREEZER, "type name"))
        self.assertEqual(assign("콘", "비유지방아이스크림", 730, "")["storage"], st.FREEZER)

    def test_mix_types_are_not_frozen_by_name(self):
        a = assign("소프트믹스", "아이스밀크믹스", 30, "제조일로부터 30일")
        self.assertEqual((a["storage"], a["detail"]), (st.FRIDGE, "table"))
        self.assertEqual(assign("x", "아이스크림믹스", 365, "")["source"], "unfilled")
        self.assertEqual(assign("x", "샤베트믹스", 365, "")["source"], "unfilled")


class FoodKeeperTest(unittest.TestCase):
    def test_fresh_meat_name_in_packaged_meat(self):
        a = assign("한돈 두꺼운삼겹살 500g", "포장육", 10, "제조일로부터 10일")
        self.assertEqual((a["storage"], a["source"], a["detail"]), (st.FRIDGE, "foodkeeper", "돼지고기"))

    def test_other_food_types_do_not_match(self):
        self.assertEqual(assign("한돈 삼겹살", "양념육", 10, "10일")["source"], "unfilled")

    def test_processed_names_do_not_match(self):
        self.assertEqual(assign("양념 삼겹살", "포장육", 10, "10일")["source"], "unfilled")

    def test_one_letter_names_must_be_the_whole_name(self):
        self.assertEqual(FK.match("통닭", "포장육"), (st.FRIDGE, "닭"))
        self.assertIsNone(FK.match("옛날닭", "포장육"))

    def test_rows_without_a_source_are_not_used(self):
        self.assertIsNone(FK.match("단감", "신선편의식품"))

    def test_long_registered_time_holds_the_fridge_back(self):
        a = assign("오성포크목살", "포장육", 270, "제조일로부터 270일")
        self.assertEqual((a["source"], a["detail"]), ("unfilled", "held back: foodkeeper 냉장"))


if __name__ == "__main__":
    unittest.main(argv=[sys.argv[0]])
