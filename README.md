# Chat Message App (WhatsApp-style)

WhatsApp-style chat app with Spring Boot backend, React frontend, and optional toxicity detection (Flask + ML).

## Structure

- **Gitdemo/demo** – Spring Boot API (REST + WebSocket), PostgreSQL, Groq bot
- **messaging-app** – React frontend (Create React App)
- **toxic.py** – Flask server for toxicity detection (optional; needs `distilbert_toxicity_model.pth`)

## Quick start

1. **Backend**  
   - Copy `Gitdemo/demo/src/main/resources/application.properties.example` to `application.properties`  
   - Set database URL, username, password, and Groq API key  
   - Run: `cd Gitdemo/demo && ./mvnw spring-boot:run` (or `mvnw.cmd` on Windows)

2. **Frontend**  
   - `cd messaging-app && npm install && npm start`  
   - App: http://localhost:3001 (or port shown in terminal)

3. **Toxicity server (optional)**  
   - Put `distilbert_toxicity_model.pth` in the project root (or set path in `toxic.py`)  
   - `pip install flask flask-cors torch transformers lime`  
   - `python toxic.py` → http://127.0.0.1:5001

## Post to GitHub

**Important:** Your real `application.properties` (with DB password and API keys) is **not** committed. Only `application.properties.example` is in the repo. Keep your local `application.properties` for development and do not add it to git.

1. **Create a new repo on GitHub**  
   - Go to [github.com/new](https://github.com/new)  
   - Name it (e.g. `Chat-Message-WhatsappStyle`), leave it empty (no README/license).

2. **Initialize and push from your project folder:**

   ```bash
   cd "C:\Users\Sachin_K\OneDrive\Desktop\Chat-Message-WhatsappStyle"
   git init
   git add .
   git status
   ```
   Confirm that `application.properties` does **not** appear in the list. If it does, it’s not ignored — fix `.gitignore` and do not add that file.

   Then:

   ```bash
   git commit -m "Initial commit: WhatsApp-style chat app"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPO_NAME.git
   git push -u origin main
   ```

3. **Replace** `YOUR_USERNAME` and `YOUR_REPO_NAME` with your GitHub username and repo name.

4. **After cloning elsewhere:**  
   Copy `application.properties.example` to `application.properties` in `Gitdemo/demo/src/main/resources/` and fill in your database and API keys.
# Messaging-app
# Messaging-app
# Messaging-app
