"""python3 tools/dictionary/test_build_frozen_rule.py

build() with a stand-in for the server's rule: which Snacks (category 16) rows go back to their old value.
"""
import collections
import types
import unittest

import build_frozen_rule

Product = collections.namedtuple("Product", "id key food_type hours text")
SNACK_FOOD_TYPES = {"과자", "캔디류", "추잉껌"}


def parse_line(line):
    parts = line.split(",")
    return (parts[0], int(parts[1]), parts[2]) if len(parts) == 3 else None


# pick: the lowest registered value, standing in for the receipt rule's chilled value
RULE = types.SimpleNamespace(
    parse_line=parse_line,
    pick=lambda products, limits: min(products, key=lambda p: p.hours),
    is_snack=lambda p: (p.food_type or "").replace(" ", "") in SNACK_FOOD_TYPES,
    usually_frozen=lambda name, endings: False,
    frozen_value=lambda products, limits, any_food_type=False: None,
    arrives_frozen=lambda product: False,
)


def corrections(lines, registry, snack_undo):
    wanted = {key: [Product(i, key, food_type, hours, None) for i, (food_type, hours) in enumerate(products)]
              for key, products in registry.items()}
    return build_frozen_rule.build(RULE, lines, wanted, {}, {}, snack_undo, [])[0]


class SnackRowsTest(unittest.TestCase):
    def test_a_name_first_registered_as_a_snack_goes_back_to_its_old_value(self):
        for food_type in sorted(SNACK_FOOD_TYPES):
            got = corrections(["새우깡,360,16"], {"새우깡": [(food_type, 4320), (food_type, 360)]},
                              {("새우깡", "16", "360"): "4320"})
            self.assertEqual([("새우깡", "16", 360, 4320)], got, food_type)

    def test_rice_cake_and_bakery_of_the_snacks_category_keep_the_short_value(self):
        # 콩떡 1 day -> 180 and 피자바게트 2 -> 365 were the food-safety error (review of SokSokServer #149);
        # the registered values here are long, so only the food type keeps the row short
        for name, food_type in (("콩떡", "떡류"), ("피자바게트", "빵류"), ("쥐치포", "조미건어포")):
            got = corrections([f"{name},720,16"], {name: [(food_type, 4320), (food_type, 720)]},
                              {(name, "16", "720"): "4320"})
            self.assertEqual([], got, name)

    def test_the_first_registration_decides_not_a_later_snack_one(self):
        got = corrections(["모찌,720,16"], {"모찌": [("떡류", 8688), ("과자", 8688), ("과자", 720)]},
                          {("모찌", "16", "720"): "8688"})
        self.assertEqual([], got)

    def test_a_snacks_category_row_the_chilled_list_never_shortened_is_left_alone(self):
        got = corrections(["꿀떡,4320,16", "꿀꽈배기,4320,16"],
                          {"꿀떡": [("떡류", 4320), ("떡류", 48)], "꿀꽈배기": [("과자", 4320), ("과자", 720)]}, {})
        self.assertEqual([], got)

    def test_a_snack_the_rule_gives_less_than_a_week_stays_short(self):
        got = corrections(["생크림과자,48,16"], {"생크림과자": [("과자", 4320), ("과자", 48)]},
                          {("생크림과자", "16", "48"): "4320"})
        self.assertEqual([], got)


if __name__ == "__main__":
    unittest.main()
