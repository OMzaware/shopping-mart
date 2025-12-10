```markdown
# Shopping Mart (Python + Java) — College Demo (with Images)

This project is a simple shopping mart demo:
- Backend: Python (Flask) + SQLite
  - Endpoints: /login, /products (GET, POST), /bill
  - Supports product image upload (multipart/form-data). Uploaded images saved into server/uploads and served at /uploads/<filename>.
- Client: Java Swing desktop app
  - Two roles: customer and cashier
  - Cashier: add products (with optional image)
  - Customer: browse items, add to cart, checkout to see bill and payment options (Card, Cash on Delivery)
- Packaging helpers: Dockerfile, docker-compose, build and package scripts
- Pre-seeded users:
  - cashier / cashierpass
  - customer / customerpass

Folder layout (expected)
- server/
  - app.py
  - requirements.txt
  - schema.sql
  - uploads/  (created at runtime; can be empty)
  - shopping.db (created at runtime)
  - Dockerfile
- java/
  - src/Main.java
  - lib/gson-2.8.9.jar  (you must add this)
  - bin/ (compiled classes; build script creates this)
- .github/workflows/ (optional CI files)
- build_client.sh
- package_release.sh
- docker-compose.yml
- README.md

Quick setup (Python server)
1. Ensure Python 3.8+ and pip are installed.
2. From project root:
   cd server
   python -m venv venv
   source venv/bin/activate   # Windows: venv\Scripts\activate
   pip install -r requirements.txt
   python app.py
   The server will run at http://127.0.0.1:5000

Quick setup (Docker server)
1. Install Docker and docker-compose.
2. From project root:
   docker-compose up --build
   The server will run at http://127.0.0.1:5000

Java client (requires Java 11+)
1. Put gson-2.8.9.jar into java/lib/
   - Download from Maven central if needed.
2. Compile (if java/bin not included):
   ./build_client.sh   # on macOS/Linux
   OR (Windows) run the javac command shown in the README.
3. Run:
   On macOS/Linux:
     java -cp "java/bin:java/lib/gson-2.8.9.jar" Main
   On Windows:
     java -cp "java\\bin;java\\lib\\gson-2.8.9.jar" Main

How to share to your friend via GitHub (simple)
1. Create a GitHub repo via github.com (New repository).
2. Upload the project files using "Add file -> Upload files" (no Git required).
3. Optionally create a Release and attach a zip (use the package_release.sh to make a zip).

Notes and safety
- This is a demo: passwords are stored plaintext and uploads are not strictly validated. Do not expose to the public Internet without adding proper security (HTTPS, auth tokens, upload size/type checks).
- If you want me to prepare a single ZIP for you or create step-by-step screenshots for Windows, tell me and I will produce them.

Enjoy the demo!
```