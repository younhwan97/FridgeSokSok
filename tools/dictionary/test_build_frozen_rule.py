"""python3 tools/dictionary/test_build_frozen_rule.py

build() with a stand-in for the server's rule: which Snacks (category 16) rows the chilled list had shortened
get a longer value again, and how long.
"""
import collections
import types
import unittest

import build_frozen_rule

Product = collections.namedtuple("Product", "id key food_type hours text")


def parse_line(line):
    parts = line.split(",")
    return (parts[0], int(parts[1]), parts[2]) if len(parts) == 3 else None


# pick stands in for the receipt rule's answer (fix_app_dictionary.pick): here, the name's last registration
RULE = types.SimpleNamespace(
    parse_line=parse_line,
    pick=lambda products, limits: products[-1],
    usually_frozen=lambda name, endings: False,
    frozen_value=lambda products, limits, any_food_type=False: None,
    arrives_frozen=lambda product: False,
)


def corrections(lines, registry, snack_undo):
    wanted = {key: [Product(i, key, food_type, hours, None) for i, (food_type, hours) in enumerate(products)]
              for key, products in registry.items()}
    return build_frozen_rule.build(RULE, lines, wanted, {}, {}, snack_undo, [])[0]


class SnackRowsTest(unittest.TestCase):
    def test_a_row_the_chilled_list_shortened_gets_the_receipt_answer_when_that_is_longer(self):
        got = corrections(["홍삼양갱,1440,16"], {"홍삼양갱": [("캔디류", 8760), ("캔디류", 8640)]},
                          {("홍삼양갱", "16", "1440"): "8760"})
        self.assertEqual([("홍삼양갱", "16", 1440, 8640)], got)

    def test_it_never_goes_above_the_value_it_had_before_the_chilled_list(self):
        got = corrections(["밤 양갱,72,16"], {"밤양갱": [("캔디류", 6480), ("캔디류", 8760)]},
                          {("밤 양갱", "16", "72"): "6480"})
        self.assertEqual([("밤 양갱", "16", 72, 6480)], got)

    def test_a_row_whose_receipt_answer_is_the_short_value_stays_short_whatever_its_food_type(self):
        # 콩떡 1 day -> 180, 모찌 1 -> 362 and 황치즈마카롱 30 -> 150 were food-safety errors of going by the
        # category or the food type (reviews of SokSokServer #149): only the receipt rule's answer counts
        for name, food_type, short, old in (("콩떡", "떡류", 24, 4320), ("모찌", "떡류", 24, 8688),
                                            ("황치즈마카롱", "과자", 720, 3600), ("초코파이", "빵류", 360, 4320)):
            got = corrections([f"{name},{short},16"], {name: [(food_type, old), (food_type, short)]},
                              {(name, "16", str(short)): str(old)})
            self.assertEqual([], got, name)

    def test_a_snacks_category_row_the_chilled_list_never_shortened_is_left_alone(self):
        got = corrections(["꿀떡,4320,16", "꿀꽈배기,720,16"],
                          {"꿀떡": [("떡류", 4320), ("떡류", 48)], "꿀꽈배기": [("과자", 720), ("과자", 4320)]}, {})
        self.assertEqual([], got)


if __name__ == "__main__":
    unittest.main()
