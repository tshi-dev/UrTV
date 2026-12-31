#!/bin/bash
# test branch only: the two page tests with and without our fonts, on the gate's own machine
for i in 1 2; do for t in islam_look link_phone_page; do
echo "== bare $i $t"; node tests/$t.test.mjs 2>&1 | grep -E "^FAIL|heights|Error|passed|FAILED"
echo "== fonts $i $t"; FONTS=$PWD/assets/fonts WEBFONTS=$PWD/assets/fonts node tests/$t.test.mjs 2>&1 | grep -E "^FAIL|heights|Error|passed|FAILED"; done; done
fc-match sans-serif:lang=ar; fc-match sans-serif
