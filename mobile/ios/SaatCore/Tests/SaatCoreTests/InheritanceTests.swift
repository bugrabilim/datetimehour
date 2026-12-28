import XCTest
@testable import SaatCore

/// Klasik feraiz örnekleri (Android InheritanceTest ile aynı)
final class InheritanceTests: XCTestCase {
    typealias I = Inheritance.Input
    private func shares(_ i: I) -> [Inheritance.Heir: String] {
        Dictionary(uniqueKeysWithValues: Inheritance.compute(i).shares.map { ($0.heir, $0.share.description) })
    }

    func testClassicCases() {
        XCTAssertEqual(shares(I(wives: 1, sons: 1)), [.wives: "1/8", .sons: "7/8"])
        XCTAssertEqual(shares(I(husband: true, father: true, mother: true)), [.husband: "1/2", .father: "1/3", .mother: "1/6"])
        XCTAssertEqual(shares(I(wives: 2, father: true, mother: true)), [.wives: "1/4", .father: "1/2", .mother: "1/4"])
        XCTAssertEqual(shares(I(sons: 1, daughters: 1)), [.sons: "2/3", .daughters: "1/3"])
        XCTAssertEqual(shares(I(daughters: 1, father: true)), [.daughters: "1/2", .father: "1/2"])
        XCTAssertEqual(shares(I(daughters: 2, sisters: 1)), [.daughters: "2/3", .sisters: "1/3"])
        XCTAssertEqual(shares(I(mother: true, brothers: 1, sisters: 1)), [.mother: "1/6", .brothers: "5/9", .sisters: "5/18"])
    }

    func testAwlRaddRest() {
        let awl = Inheritance.compute(I(husband: true, sisters: 2))
        XCTAssertTrue(awl.awl)
        XCTAssertEqual(shares(I(husband: true, sisters: 2)), [.husband: "3/7", .sisters: "4/7"])
        XCTAssertTrue(Inheritance.compute(I(wives: 1, daughters: 1, mother: true)).radd)
        XCTAssertEqual(shares(I(wives: 1, daughters: 1, mother: true)), [.wives: "1/8", .daughters: "21/32", .mother: "7/32"])
        XCTAssertEqual(shares(I(husband: true)), [.husband: "1/2", .rest: "1/2"])
        XCTAssertTrue(Inheritance.compute(I()).shares.isEmpty)
        XCTAssertTrue(Inheritance.compute(I(sons: 2, brothers: 3)).siblingsBlocked)
        XCTAssertEqual(shares(I(sons: 2, brothers: 3)), [.sons: "1/1"])
        for i in [I(husband: true, daughters: 2, father: true, mother: true), I(wives: 4, sons: 3, daughters: 5, mother: true)] {
            XCTAssertEqual(Inheritance.compute(i).shares.reduce(Inheritance.Frac.zero) { $0 + $1.share }, .one)
        }
    }
}
