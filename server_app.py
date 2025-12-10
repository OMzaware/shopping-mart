from flask import Flask, request, jsonify, g, send_from_directory, url_for
from flask_cors import CORS
import sqlite3
import os
import uuid
from werkzeug.utils import secure_filename

DB_PATH = 'shopping.db'
UPLOAD_FOLDER = 'uploads'
ALLOWED_EXTENSIONS = {'png', 'jpg', 'jpeg', 'gif'}

app = Flask(__name__)
CORS(app)
app.config['UPLOAD_FOLDER'] = UPLOAD_FOLDER
os.makedirs(UPLOAD_FOLDER, exist_ok=True)

def allowed_file(filename):
    if not filename:
        return False
    return '.' in filename and filename.rsplit('.', 1)[1].lower() in ALLOWED_EXTENSIONS

def get_db():
    db = getattr(g, '_database', None)
    need_init = not os.path.exists(DB_PATH)
    if db is None:
        db = g._database = sqlite3.connect(DB_PATH)
        db.row_factory = sqlite3.Row
    if need_init:
        init_db(db)
    else:
        # Ensure image_path column exists for older DBs
        cur = db.cursor()
        cur.execute("PRAGMA table_info(products);")
        cols = [r['name'] for r in cur.fetchall()]
        if 'image_path' not in cols:
            cur.execute("ALTER TABLE products ADD COLUMN image_path TEXT;")
            db.commit()
    return db

def init_db(db):
    cur = db.cursor()
    cur.execute('''
    CREATE TABLE users (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        username TEXT UNIQUE NOT NULL,
        password TEXT NOT NULL,
        role TEXT NOT NULL
    );
    ''')
    cur.execute('''
    CREATE TABLE products (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL,
        price REAL NOT NULL,
        stock INTEGER NOT NULL,
        image_path TEXT
    );
    ''')
    # sample users
    cur.execute("INSERT INTO users (username, password, role) VALUES (?, ?, ?)", ("cashier", "cashierpass", "cashier"))
    cur.execute("INSERT INTO users (username, password, role) VALUES (?, ?, ?)", ("customer", "customerpass", "customer"))
    # sample products
    cur.execute("INSERT INTO products (name, price, stock) VALUES (?, ?, ?)", ("Apple", 0.5, 100))
    cur.execute("INSERT INTO products (name, price, stock) VALUES (?, ?, ?)", ("Bread", 1.25, 50))
    cur.execute("INSERT INTO products (name, price, stock) VALUES (?, ?, ?)", ("Milk", 0.99, 30))
    db.commit()

@app.teardown_appcontext
def close_connection(exception):
    db = getattr(g, '_database', None)
    if db is not None:
        db.close()

@app.route('/uploads/<path:filename>')
def uploaded_file(filename):
    return send_from_directory(app.config['UPLOAD_FOLDER'], filename)

@app.route('/login', methods=['POST'])
def login():
    data = request.get_json() or {}
    username = data.get('username', '')
    password = data.get('password', '')
    role = data.get('role', '')
    cur = get_db().cursor()
    cur.execute("SELECT id, username, role FROM users WHERE username = ? AND password = ? AND role = ?", (username, password, role))
    row = cur.fetchone()
    if not row:
        return jsonify({"ok": False, "message": "Invalid credentials"}), 401
    return jsonify({"ok": True, "user": {"id": row["id"], "username": row["username"], "role": row["role"]}})

@app.route('/products', methods=['GET', 'POST'])
def products():
    db = get_db()
    cur = db.cursor()
    if request.method == 'GET':
        cur.execute("SELECT id, name, price, stock, image_path FROM products")
        rows = cur.fetchall()
        items = []
        for r in rows:
            image_path = r["image_path"]
            image_url = None
            if image_path:
                image_url = request.host_url.rstrip('/') + url_for('uploaded_file', filename=image_path)
            items.append({"id": r["id"], "name": r["name"], "price": r["price"], "stock": r["stock"], "image_url": image_url})
        return jsonify({"ok": True, "products": items})
    else:
        # Accept multipart/form-data with optional file, or JSON
        if request.content_type and request.content_type.startswith('multipart/form-data'):
            name = request.form.get('name')
            price = request.form.get('price')
            stock = request.form.get('stock', 0)
            file = request.files.get('image')
            image_filename = None
            if file and allowed_file(file.filename):
                filename = secure_filename(file.filename)
                unique_name = f"{uuid.uuid4().hex}_{filename}"
                save_path = os.path.join(app.config['UPLOAD_FOLDER'], unique_name)
                file.save(save_path)
                image_filename = unique_name
            if not name or price is None:
                return jsonify({"ok": False, "message": "name and price required"}), 400
            cur.execute("INSERT INTO products (name, price, stock, image_path) VALUES (?, ?, ?, ?)", (name, float(price), int(stock), image_filename))
            db.commit()
            pid = cur.lastrowid
            image_url = None
            if image_filename:
                image_url = request.host_url.rstrip('/') + url_for('uploaded_file', filename=image_filename)
            return jsonify({"ok": True, "product": {"id": pid, "name": name, "price": float(price), "stock": int(stock), "image_url": image_url}}), 201
        else:
            data = request.get_json() or {}
            name = data.get('name')
            price = data.get('price')
            stock = data.get('stock', 0)
            if not name or price is None:
                return jsonify({"ok": False, "message": "name and price required"}), 400
            cur.execute("INSERT INTO products (name, price, stock) VALUES (?, ?, ?)", (name, float(price), int(stock)))
            db.commit()
            pid = cur.lastrowid
            return jsonify({"ok": True, "product": {"id": pid, "name": name, "price": float(price), "stock": int(stock)}}), 201

@app.route('/bill', methods=['POST'])
def bill():
    data = request.get_json() or {}
    items = data.get('items', [])
    if not isinstance(items, list) or len(items) == 0:
        return jsonify({"ok": False, "message": "items must be a non-empty list"}), 400
    cur = get_db().cursor()
    lines = []
    subtotal = 0.0
    for it in items:
        pid = int(it.get('product_id', 0))
        qty = int(it.get('qty', 0))
        if qty <= 0:
            continue
        cur.execute("SELECT id, name, price, stock FROM products WHERE id = ?", (pid,))
        p = cur.fetchone()
        if not p:
            continue
        name = p['name']
        price = float(p['price'])
        if qty > p['stock']:
            qty = p['stock']
        line_total = round(price * qty, 2)
        lines.append({"product_id": pid, "name": name, "price": price, "qty": qty, "line_total": line_total})
        subtotal += line_total
    subtotal = round(subtotal, 2)
    tax = round(subtotal * 0.05, 2)
    total = round(subtotal + tax, 2)
    payment_options = ["Card", "Cash on Delivery"]
    return jsonify({"ok": True, "bill": {"lines": lines, "subtotal": subtotal, "tax": tax, "total": total, "payment_options": payment_options}})

if __name__ == '__main__':
    print("Starting server on http://127.0.0.1:5000")
    app.run(debug=True)