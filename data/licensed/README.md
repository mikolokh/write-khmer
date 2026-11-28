# Licensed dictionary data (PLACEHOLDER)

Put the licensed export of **វចនានុក្រមខ្មែរ ឆ្នាំ២០២២** (National Council of Khmer Language,
Royal Academy of Cambodia) here. Everything in this folder except this file is git-ignored.

Expected file: `khmer_dict_2022.csv` (UTF-8, header row)

| column      | required | example   |
|-------------|----------|-----------|
| headword    | yes      | ស្ត្រី     |
| pos         | no       | n.        |
| frequency   | no       | 18233     |

Do **not** scrape nckl.rac.gov.kh or its app. Until a licence is in place the build uses
`data/sample/` instead. The dictionary build script is added in a later step (`tools/dictbuild/`).
