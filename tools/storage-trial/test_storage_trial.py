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

FRESH = [
    {"group": "meat", "item_name": "돼지고기", "aliases": "삼겹살|목살|한돈", "storage": "fridge", "match": "close"},
    {"group": "poultry", "item_name": "닭", "aliases": "생닭|통닭", "storage": "fridge", "match": "exact"},
    {"group": "vegetable", "item_name": "감자", "aliases": "", "storage": "pantry", "match": "exact"},
    {"group": "fruit", "item_name": "감", "aliases": "단감", "storage": "fridge", "match": "none"},
]
FK = st.FoodKeeper(FRESH)
TYPES = {"커피": st.ROOM, "두부": st.FRIDGE, "분쇄가공육제품": st.FREEZER}
LIMITS = {"두부": 23 * 24, "포장육": 60 * 24, "분쇄가공육제품": 30 * 24}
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
