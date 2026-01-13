# GitHub Activity CLI (Java)

A lightweight command-line application built using **core Java** that fetches and displays the recent public activity of a GitHub user.

This project demonstrates working with REST APIs, handling JSON data manually, and building CLI tools without external libraries.

---

## 🚀 Features

- Fetches recent GitHub activity using GitHub REST API
- Supports Push, Issue, and Star events
- Clean, human-readable terminal output
- No external libraries or frameworks
- Fast execution and minimal setup

---

## 🛠️ Tech Stack

- Java (Core Java APIs)
- GitHub REST API
- CLI-based application

---

## 📦 Project Structure

github-activity-cli/
├── src/
│ └── GitHubActivity.java
├── README.md
└── .gitignore

---

## ▶️ How to Run

### Compile

```bash
javac src/GitHubActivity.java

Execute
java -cp src GitHubActivity <github-username>

Example
java -cp src GitHubActivity kamranahmedse

📌 Sample Output
- Pushed 3 commits to kamranahmedse/developer-roadmap
- Opened a new issue in kamranahmedse/developer-roadmap
- Starred kamranahmedse/developer-roadmap

🧠 Key Learnings

Handling command-line arguments in Java

Making HTTP requests using HttpURLConnection

Parsing JSON responses without third-party libraries

Error handling for API failures

Designing lightweight CLI applications

🔮 Future Enhancements

Filter activity by event type

Cache API responses

Convert to Spring Boot REST API

Add Maven support
```
