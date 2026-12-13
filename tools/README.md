# 重新生成字数据

```
# 1. 笔画数据（npm 包）
mkdir -p /tmp/hwd && cd /tmp/hwd && npm pack hanzi-writer-data && tar xzf hanzi-writer-data-*.tgz
# 2. 字典
curl -O https://raw.githubusercontent.com/skishore/makemeahanzi/master/dictionary.txt
# 3. HSK 3.0 字表
curl -O https://raw.githubusercontent.com/ivankra/hsk30/master/hsk30-chars.csv
# 4. 在仓库根目录运行
python3 tools/build_data.py --strokes /tmp/hwd/package --dict dictionary.txt --hsk hsk30-chars.csv
```

输出 `data/hanzi.tsv.gz` 和 `app/src/main/assets/hsk.json`。
