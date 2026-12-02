import { test } from "node:test";
import assert from "node:assert/strict";
import { holidaysFor, holidaysIn } from "../src/celebrate.mjs";

/* getLanguages() iç diziyi döndürür ve getHolidays(yıl, dil) dili o dizinin başına ekler: önbellekteki örneğin dil sırası
   çağrılardan sonra bozulmamalı, dilsiz çağrı ülkenin kendi dilinde ad vermeli */
test("tatil örneğinin dil listesi çağrılardan sonra bozulmaz", () => {
  const entry = holidaysFor("DE");
  assert.ok(entry, "DE örneği");
  const first = [...entry.h.getLanguages()];
  assert.equal(first[0], "de");
  const name = (list) => list.find((x) => x.date.startsWith("2026-10-03")).name;
  assert.equal(name(holidaysIn(entry, 2026, "en")), "National Holiday");
  assert.deepEqual(entry.h.getLanguages(), first);
  holidaysIn(entry, 2026, "tr");
  assert.deepEqual(entry.h.getLanguages(), first);
  assert.equal(name(holidaysIn(entry, 2026)), "Tag der Deutschen Einheit");
  assert.deepEqual(entry.h.getLanguages(), first);
  assert.deepEqual(entry.langs, first, "saklanan kopya da bozulmaz");
});
