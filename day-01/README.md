# Day 1: The threat model

What I built: ...

What it printed: ...

What I learned: ...

![output](output_day1.png)

> How: open Day 1 in your ByteClass classroom and do its 5 steps, all in the browser. Fill the 3 lines above. Upload your screenshot as output_day1.png (that exact name) so the picture line shows it.

---
<details><summary>Only if you use a laptop with Git (not needed in the browser)</summary>

## Learn
- Every route, who can call it
- What it takes in
- What could go wrong (STRIDE)

## Steps
1. Open your repo folder. Laptop: open Git Bash (Windows) or Terminal (Mac / Linux) and run `cd cbc-internship-java-backend-l11` then `git pull`. Colab: in a cell run `!git clone https://github.com/<your-username>/cbc-internship-java-backend-l11.git` (first time only), then `%cd cbc-internship-java-backend-l11` and `!git pull`; in Colab put `!` before every command below.
2. Not done Day 0 yet? Do it first (open Day 0 above): your repo `cbc-internship-java-backend-l11` must be on GitHub before you start.
3. Make the folder: `mkdir -p tools day-01` (it is fine if it is already there).
4. Make the file `tools/seckit.py`: in VS Code press File > New File, paste the part of the Script above from the line `# ===== tools/seckit.py =====` down to the next `# =====` line, press Ctrl + S (Mac: Cmd + S) and save it as `tools/seckit.py`. Colab: start a new cell with the line `%%writefile tools/seckit.py`, paste the script under it and run the cell.
5. Make the file `tools/threats.py`: in VS Code press File > New File, paste the part of the Script above from the line `# ===== tools/threats.py =====` down to the next `# =====` line, press Ctrl + S (Mac: Cmd + S) and save it as `tools/threats.py`. Colab: start a new cell with the line `%%writefile tools/threats.py`, paste the script under it and run the cell.
6. Make the file `day-01/threats.py`: in VS Code press File > New File, paste the part of the Script above from the line `# ===== day-01/threats.py =====` down to the next `# =====` line, press Ctrl + S (Mac: Cmd + S) and save it as `day-01/threats.py`. Colab: start a new cell with the line `%%writefile day-01/threats.py`, paste the script under it and run the cell.
7. Run it from the repo folder: `python day-01/threats.py`. Colab: `!python day-01/threats.py`.
8. Read what it prints. No red error? Good. Take a screenshot of the output (Windows: Win + Shift + S, Mac: Cmd + Shift + 4) and save it as `output_day1.png`.
9. Make your Level 11 repo from the starter link in ByteClass: it is your order check as v2.4, fast and cheap (all Level 10 work in). Open it in GitHub Codespaces (JDK ready) or use Temurin JDK 21 (free) on your laptop.
10. Add tools/seckit.py and tools/threats.py from today's task.
11. Read project/THREATS.md: which route worries you most?
12. Finish `day-01/README.md`: 3 short lines (what you built, what it printed, one thing you learned) plus your answers to the steps above. Save the screenshot in the same folder as `output_day1.png` and add the line `![output](output_day1.png)`.
13. Save it on GitHub: `git add .` then `git commit -m "Day 1: The threat model"` then `git push`. (No Git on this computer? On your repo page press Add file > Upload files, drop the files into the right folder and press Commit changes.)
14. Open https://github.com/<your-username>/cbc-internship-java-backend-l11/tree/main/day-01 and check your files are there. Copy that address, paste it in the Day 1 box below and press Send. Day 2 opens at once.
15. Stuck? `ModuleNotFoundError` = run `pip install -r requirements.txt`. `python: command not found` = use `python3`. `No such file or directory` / `FileNotFoundError` = you are not in the repo folder: run `cd cbc-internship-java-backend-l11` first. Still stuck: ask in the class Q&A with a screenshot.

## Task
Write the threat model of your order check app: every route, who can call it and what could go wrong.

## Run
```
python day-01/threats.py
```

Put your work in this folder, push, and send the folder link in ByteClass.

</details>
