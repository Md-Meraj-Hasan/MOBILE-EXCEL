import assert from 'node:assert/strict';
import { HyperFormula } from 'hyperformula';

function normalizeFormulaBooleans(value) {
  if (typeof value !== 'string' || value.charAt(0) !== '=') return value;
  let output = '', token = '', inString = false;
  const flush = (nextChar = '') => {
    if (token) {
      const upper = token.toUpperCase();
      // Normalize Excel CONCAT alias only when it is a function call.
      if (upper === 'CONCAT' && nextChar === '(') output += 'CONCATENATE';
      else output += upper === 'TRUE' && nextChar !== '(' ? 'TRUE()' : upper === 'FALSE' && nextChar !== '(' ? 'FALSE()' : token;
      token = '';
    }
  };
  for (let i = 0; i < value.length; i++) {
    const ch = value[i];
    if (inString) {
      output += ch;
      if (ch === '"') {
        if (value[i + 1] === '"') output += value[++i];
        else inString = false;
      }
      continue;
    }
    if (ch === '"') { flush(ch); output += ch; inString = true; continue; }
    if (/[A-Za-z0-9_.]/.test(ch)) { token += ch; continue; }
    flush(ch); output += ch;
  }
  flush('');
  return output;
}

// Excel compatibility shims for functions that differ across calculation engines.
  // Rewrites are applied only to the in-memory formula sent to HyperFormula; the
  // user's original formula text remains untouched in the workbook.
function splitCompatibilityArgs(source) {
    const args = []; let start = 0, depth = 0, quoted = false;
    for (let i = 0; i < source.length; i++) {
      const ch = source[i];
      if (ch === '"') {
        if (quoted && source[i + 1] === '"') { i++; continue; }
        quoted = !quoted;
      } else if (!quoted) {
        if (ch === '(') depth++;
        else if (ch === ')') depth--;
        else if (ch === ',' && depth === 0) { args.push(source.slice(start, i).trim()); start = i + 1; }
      }
    }
    args.push(source.slice(start).trim());
    return args;
}
function rewriteCompatibilityExpression(expression) {
    let output = '', i = 0;
    while (i < expression.length) {
      const ch = expression[i];
      if (ch === '"') {
        const start = i++;
        while (i < expression.length) {
          if (expression[i] === '"' && expression[i + 1] === '"') { i += 2; continue; }
          if (expression[i++] === '"') break;
        }
        output += expression.slice(start, i);
        continue;
      }
      if (/[A-Za-z_]/.test(ch)) {
        const start = i++;
        while (i < expression.length && /[A-Za-z0-9_.]/.test(expression[i])) i++;
        const name = expression.slice(start, i);
        let open = i;
        while (open < expression.length && /\s/.test(expression[open])) open++;
        if (expression[open] === '(') {
          let depth = 0, quoted = false, end = -1;
          for (let j = open; j < expression.length; j++) {
            const c = expression[j];
            if (c === '"') {
              if (quoted && expression[j + 1] === '"') { j++; continue; }
              quoted = !quoted;
            } else if (!quoted) {
              if (c === '(') depth++;
              else if (c === ')' && --depth === 0) { end = j; break; }
            }
          }
          if (end >= 0) {
            const args = splitCompatibilityArgs(expression.slice(open + 1, end))
              .map(rewriteCompatibilityExpression);
            const fn = name.toUpperCase();
            if (fn === 'INT' && args.length === 1) {
              const value = args[0];
              output += 'IF((' + value + ')<0,-ROUNDUP(ABS(' + value + '),0),ROUNDDOWN(' + value + ',0))';
            } else if (fn === 'RANK.EQ' && args.length >= 2 && args.length <= 3) {
              const order = args.length === 3 && args[2] !== '' ? args[2] : '0';
              output += 'COUNTIF(' + args[1] + ',IF((' + order + ')=0,">","<")&(' + args[0] + '))+1';
            } else {
              output += name + '(' + args.join(',') + ')';
            }
            i = end + 1;
            continue;
          }
        }
        output += name;
        continue;
      }
      output += ch;
      i++;
    }
    return output;
}
function normalizeExcelCompatibility(value) {
    if (typeof value !== 'string' || value.charAt(0) !== '=') return value;
    const normalized = normalizeFormulaBooleans(value);
    return '=' + rewriteCompatibilityExpression(normalized.slice(1));
}

const hf = HyperFormula.buildFromSheets({
  Sheet1: [
    ['ID', 'Item', 'Price'],
    [101, 'Pen', 2],
    [105, 'Notebook', 5],
    [108, 'Pencil', 3],
  ],
  Sheet2: [
    ['=SUM(Sheet1!C2:C4)'],
    ['=VLOOKUP(105,Sheet1!A2:C4,2,FALSE())'],
    ['=XLOOKUP(108,Sheet1!A2:A4,Sheet1!B2:B4,"Not Found")'],
    ['=1/0'],
    ['=TRUE()'],
    ['', '', '', '', '=FILTER(Sheet1!B2:B4,Sheet1!C2:C4>2)'],
  ],
}, { licenseKey: 'gpl-v3' });
const value = (row) => hf.getCellValue({ sheet: hf.getSheetId('Sheet2'), row, col: 0 });
assert.equal(value(0), 10, 'cross-sheet SUM');
assert.equal(value(1), 'Notebook', 'VLOOKUP exact match');
assert.equal(value(2), 'Pencil', 'XLOOKUP exact match');
assert.equal(value(3)?.value, '#DIV/0!', 'Excel error propagation');
assert.equal(value(4), true, 'boolean function value');
const concatEngine = HyperFormula.buildFromArray([[normalizeFormulaBooleans('=CONCAT("Nice","Excel")')]], { licenseKey: 'gpl-v3' });
assert.equal(concatEngine.getCellValue({ sheet: 0, row: 0, col: 0 }), 'NiceExcel', 'Excel CONCAT alias');
concatEngine.destroy();
const filterAnchor = { sheet: hf.getSheetId('Sheet2'), row: 5, col: 4 };
const filterSpill = { sheet: hf.getSheetId('Sheet2'), row: 6, col: 4 };
assert.equal(hf.getCellValue(filterAnchor), 'Notebook', 'FILTER first result');
assert.equal(hf.isCellPartOfArray(filterSpill), true, 'FILTER result cell belongs to array');
assert.equal(hf.getCellValue(filterSpill), 'Pencil', 'FILTER second result');
const dimensions = hf.getSheetDimensions(filterAnchor.sheet);
const values = hf.getAllSheetsValues().Sheet2;
const formulas = hf.getAllSheetsFormulas().Sheet2;
const spillCells = {};
for (let row = 0; row < formulas.length && row < 10000; row++) {
  for (let col = 0; col < (formulas[row] || []).length && col < 512; col++) {
    if (!formulas[row][col]) continue;
    const anchor = { sheet: filterAnchor.sheet, row, col };
    if (!hf.isCellPartOfArray(anchor)) continue;
    let height = 1, width = 1;
    while (row + height < dimensions.height && hf.isCellPartOfArray({ sheet: filterAnchor.sheet, row: row + height, col })) height++;
    while (col + width < dimensions.width && hf.isCellPartOfArray({ sheet: filterAnchor.sheet, row, col: col + width })) width++;
    for (let spillRow = row; spillRow < row + height; spillRow++) {
      for (let spillCol = col; spillCol < col + width; spillCol++) {
        if (spillRow === row && spillCol === col) continue;
        let n = spillCol + 1, letters = '';
        while (n > 0) { const rem = (n - 1) % 26; letters = String.fromCharCode(65 + rem) + letters; n = Math.floor((n - 1) / 26); }
        spillCells['Sheet2!' + letters + (spillRow + 1)] = values[spillRow]?.[spillCol];
      }
    }
  }
}
assert.equal(spillCells['Sheet2!E7'], 'Pencil', 'native array spill extraction');
// Reproduce the exact COUNTIF and MATCH formulas visible in the user's
// Formula Tests workbook, including absolute references and helper columns J/M.
const compatibilityRows = Array.from({ length: 14 }, () => Array(13).fill(null));
[10, 20, 30, 40, 50, 60].forEach((value, index) => { compatibilityRows[index + 1][9] = value; });
['P01', 'P02', 'P03', 'P04', 'P05'].forEach((value, index) => { compatibilityRows[index + 1][12] = value; });
compatibilityRows[1][3] = '=COUNTIF($J$2:$J$7,">10")';
compatibilityRows[13][3] = '=MATCH("P04",$M$2:$M$6,0)';
const compatibility = HyperFormula.buildFromSheets(
  { 'Formula Tests': compatibilityRows },
  { licenseKey: 'gpl-v3' }
);
const testSheet = compatibility.getSheetId('Formula Tests');
assert.equal(compatibility.getCellValue({ sheet: testSheet, row: 1, col: 3 }), 5, 'exact COUNTIF absolute-range test');
assert.equal(compatibility.getCellValue({ sheet: testSheet, row: 13, col: 3 }), 4, 'exact MATCH absolute-range test');
// Regression coverage for the exact boolean and lookup formulas reported
// by the Android FORMULA_VALUE diagnostics. Keep HLOOKUP and VLOOKUP in
// separate sheets because the user's two sample ranges overlap at M2:N4.
const regression = HyperFormula.buildFromSheets({
  BooleanTests: [
    [normalizeFormulaBooleans('=AND(TRUE,TRUE,1=1)'), normalizeFormulaBooleans('=OR(FALSE,FALSE,2=2)'), normalizeFormulaBooleans('=NOT(FALSE)')],
    ['=AND(TRUE(),TRUE(),1=1)', '=OR(FALSE(),FALSE(),2=2)', '=NOT(FALSE())'],
    [normalizeFormulaBooleans('=TRUE'), normalizeFormulaBooleans('=FALSE'), '=TRUE()'],
  ],
  HLookupTests: [
    [],
    [],
    [],
  ],
  VLookupTests: [
    [],
    [],
    [],
    [],
  ],
}, { licenseKey: 'gpl-v3' });
const boolSheet = regression.getSheetId('BooleanTests');
const boolValue = (row, col) => regression.getCellValue({ sheet: boolSheet, row, col });
const hSheet = regression.getSheetId('HLookupTests');
const vSheet = regression.getSheetId('VLookupTests');
regression.setCellContents({ sheet: hSheet, row: 1, col: 12 }, [
  ['Q1', 'Q2', 'Q3'],
  ['Jan', 'Feb', 'Mar'],
  [100, 200, 300],
]);
regression.setCellContents({ sheet: hSheet, row: 0, col: 0 }, [[normalizeFormulaBooleans('=HLOOKUP("Q2",M2:O4,3,FALSE)')]]);
regression.setCellContents({ sheet: vSheet, row: 1, col: 12 }, [
  ['A', 100],
  ['B', 200],
  ['C', 300],
  ['D', 400],
]);
regression.setCellContents({ sheet: vSheet, row: 0, col: 0 }, [[normalizeFormulaBooleans('=VLOOKUP("B",M2:N5,2,FALSE)')]]);
assert.equal(normalizeFormulaBooleans('="FALSE"'), '="FALSE"', 'quoted boolean-looking text is preserved');
assert.equal(normalizeFormulaBooleans('=TRUEVALUE'), '=TRUEVALUE', 'longer identifiers are preserved');
assert.equal(normalizeFormulaBooleans('=TRUE()'), '=TRUE()', 'existing boolean function calls are preserved');
const regressionResults = {
  andBareTrue: boolValue(0, 0),
  orBareFalse: boolValue(0, 1),
  notBareFalse: boolValue(0, 2),
  andFunctionControl: boolValue(1, 0),
  orFunctionControl: boolValue(1, 1),
  notFunctionControl: boolValue(1, 2),
  bareTrue: boolValue(2, 0),
  bareFalse: boolValue(2, 1),
  trueFunctionControl: boolValue(2, 2),
  hlookupBareFalse: regression.getCellValue({ sheet: hSheet, row: 0, col: 0 }),
  vlookupBareFalse: regression.getCellValue({ sheet: vSheet, row: 0, col: 0 }),
};
console.log('Boolean/lookup regression results:', JSON.stringify(regressionResults));
const expectedRegressionResults = {
  andBareTrue: true, orBareFalse: true, notBareFalse: true,
  andFunctionControl: true, orFunctionControl: true, notFunctionControl: true,
  bareTrue: true, bareFalse: false, trueFunctionControl: true,
  hlookupBareFalse: 200, vlookupBareFalse: 200,
};
assert.deepEqual(regressionResults, expectedRegressionResults, 'boolean and lookup formula compatibility');

// Reproduce every one of the 32 lookup cases in the uploaded Next Tests 6 workbook.
const lookupRows = Array.from({ length: 35 }, () => Array(15).fill(null));
const put = (row, col, values) => values.forEach((value, offset) => { lookupRows[row][col + offset] = value; });
put(2, 9, [101, 'Asha', 45000]);
put(3, 9, [102, 'Bilal', 48000]);
put(4, 9, [103, 'Chirag', 52000]);
put(5, 9, [104, 'Ravi', 55000]);
put(6, 9, [105, 'Noor', 58000]);
put(7, 9, [105, 'Omar', 61000]);
put(11, 9, [0, 'Bronze']);
put(12, 9, [10, 'Bronze']);
put(13, 9, [20, 'Silver']);
put(14, 9, [30, 'Gold']);
put(15, 9, [40, 'Platinum']);
put(16, 9, [50, 'Diamond']);
put(20, 9, ['EMP-A', 'Asha', 'HR']);
put(21, 9, ['EMP-B', 'Bilal', 'IT']);
put(22, 9, ['EMP-C', 'Chirag', 'Sales']);
put(23, 9, ['EMP-D', 'Diya', 'Finance']);
put(24, 9, ['EMP-E', 'Eshan', 'Admin']);
put(27, 9, ['ID', 201, 202, 203, 204]);
put(28, 9, ['Name', 'Asha', 'Bilal', 'Chirag', 'Ravi']);
put(29, 9, ['Salary', 45000, 48000, 52000, 55000]);
put(32, 10, [0, 10, 20, 30]);
put(33, 10, ['Bronze', 'Bronze', 'Silver', 'Gold']);
const lookupFormulas = [
  '=VLOOKUP(101,$J$3:$L$8,2,FALSE)',
  '=VLOOKUP(104,$J$3:$L$8,2,FALSE)',
  '=VLOOKUP(103,$J$3:$L$8,3,FALSE)',
  '=VLOOKUP(105,$J$3:$L$8,2,FALSE)',
  '=VLOOKUP(999,$J$3:$L$8,2,FALSE)',
  '=VLOOKUP(101,$J$3:$L$8,4,FALSE)',
  '=VLOOKUP(101,$J$3:$L$8,0,FALSE)',
  '=VLOOKUP(25,$J$12:$K$17,2,TRUE)',
  '=VLOOKUP(-5,$J$12:$K$17,2,TRUE)',
  '=VLOOKUP("emp-b",$J$21:$L$25,2,FALSE)',
  '=VLOOKUP("Bilal",$J$21:$L$25,2,FALSE)',
  '=HLOOKUP(201,$J$28:$N$30,2,FALSE)',
  '=HLOOKUP(204,$J$28:$N$30,2,FALSE)',
  '=HLOOKUP(203,$J$28:$N$30,3,FALSE)',
  '=HLOOKUP(999,$J$28:$N$30,2,FALSE)',
  '=HLOOKUP(201,$J$28:$N$30,4,FALSE)',
  '=HLOOKUP(201,$J$28:$N$30,0,FALSE)',
  '=HLOOKUP(25,$K$33:$N$34,2,TRUE)',
  '=HLOOKUP(-5,$K$33:$N$34,2,TRUE)',
  '=XLOOKUP(101,$J$3:$J$8,$K$3:$K$8)',
  '=XLOOKUP(103,$J$3:$J$8,$L$3:$L$8)',
  '=XLOOKUP(999,$J$3:$J$8,$K$3:$K$8,"Missing ID")',
  '=XLOOKUP(999,$J$3:$J$8,$K$3:$K$8)',
  '=XLOOKUP(105,$J$3:$J$8,$K$3:$K$8)',
  '=XLOOKUP(105,$J$3:$J$8,$K$3:$K$8,,0,-1)',
  '=XLOOKUP(25,$J$12:$J$17,$K$12:$K$17,,-1)',
  '=XLOOKUP(26,$J$12:$J$17,$K$12:$K$17,,1)',
  '=XLOOKUP("EMP-*",$J$21:$J$25,$K$21:$K$25,"Missing",2)',
  '=XLOOKUP(203,$K$28:$N$28,$K$30:$N$30)',
  '=XLOOKUP("rAvI",$K$29:$N$29,$K$30:$N$30)',
  '=XLOOKUP(101,$J$3:$J$8,$K$3:$K$7)',
  '=XLOOKUP(105,$J$3:$J$8,$K$3:$K$8,,0,-1)',
];
const lookupExpected = [
  'Asha','Ravi',52000,'Noor','#N/A','#REF!','#VALUE!','Silver','#N/A','Bilal','#N/A',
  'Asha','Ravi',52000,'#N/A','#REF!','#VALUE!','Silver','#N/A','Asha',52000,'Missing ID',
  '#N/A','Noor','Omar','Silver','Gold','Asha',52000,55000,'#VALUE!','Omar'
];
lookupFormulas.forEach((formula, row) => { lookupRows[row][0] = normalizeExcelCompatibility(formula); });
const lookupEngine = HyperFormula.buildFromArray(lookupRows, { licenseKey: 'gpl-v3', useArrayArithmetic: true });
const lookupActual = lookupFormulas.map((_, row) => {
  const value = lookupEngine.getCellValue({ sheet: 0, row, col: 0 });
  return value && typeof value === 'object' && typeof value.value === 'string' ? value.value : value;
});
assert.deepEqual(lookupActual, lookupExpected, 'all 32 Next Tests 6 lookup cases');
lookupEngine.destroy();

// Excel-compatible negative INT rounding and RANK.EQ compatibility.
const compatRows = Array.from({ length: 6 }, () => Array(11).fill(null));
compatRows[0][0] = normalizeExcelCompatibility('=INT(-4.2)');
compatRows[1][0] = normalizeExcelCompatibility('=INT(4.2)');
compatRows[2][0] = normalizeExcelCompatibility('=RANK.EQ(40,K2:K6,0)');
[50, 40, 30, 20, 10].forEach((value, index) => { compatRows[index + 1][10] = value; });
const compatEngine = HyperFormula.buildFromArray(compatRows, { licenseKey: 'gpl-v3' });
assert.equal(compatEngine.getCellValue({ sheet: 0, row: 0, col: 0 }), -5, 'INT(-4.2) rounds down');
assert.equal(compatEngine.getCellValue({ sheet: 0, row: 1, col: 0 }), 4, 'INT(4.2) rounds down');
assert.equal(compatEngine.getCellValue({ sheet: 0, row: 2, col: 0 }), 2, 'RANK.EQ descending rank');
compatEngine.destroy();

regression.destroy();
compatibility.destroy();
hf.destroy();
console.log('HyperFormula GPLv3 smoke tests passed: SUM, cross-sheet references, VLOOKUP, XLOOKUP, FILTER array cells, booleans, COUNTIF, MATCH, and #DIV/0!. SUM, cross-sheet references, VLOOKUP, XLOOKUP, FILTER array cells, booleans, and #DIV/0!.');
