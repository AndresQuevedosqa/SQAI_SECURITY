
import jwt
import time
import os
import argparse
import mysql.connector

def get_db_connection():
    return mysql.connector.connect(
        host=os.environ.get("MYSQL_HOST", "localhost"),
        port=int(os.environ.get("MYSQL_PORT", 3306)),
        user=os.environ.get("MYSQL_USER", "admin"),
        password=os.environ.get("MYSQL_PASSWORD", "Colombia2025*"),
        database=os.environ.get("MYSQL_DATABASE", "db_testing_kh")
    )

def get_superadmin_data(cursor, email):
    cursor.execute("SELECT id, username, email, token_version FROM users WHERE email=%s", (email,))
    user = cursor.fetchone()
    if not user:
        raise Exception(f"User {email} not found")
    user_id, username, email, token_version = user
    # Get roles
    cursor.execute("""
        SELECT r.id, r.name FROM user_roles ur
        JOIN roles r ON ur.role_id = r.id
        WHERE ur.user_id = %s
    """, (user_id,))
    roles = [row[1] for row in cursor.fetchall()]
    # Get permissions (as strings)
    cursor.execute("""
        SELECT DISTINCT p.name FROM user_roles ur
        JOIN roles r ON ur.role_id = r.id
        JOIN role_permissions rp ON r.id = rp.role_id
        JOIN permissions p ON rp.permission_id = p.id
        WHERE ur.user_id = %s
    """, (user_id,))
    permissions = [row[0] for row in cursor.fetchall()]
    return {
        "sub": email,
        "email": email,
        "username": username,
        "roles": roles,
        "permissions": permissions,
        "tokenVersion": token_version
    }

def main():
    parser = argparse.ArgumentParser(description="Genera un JWT real para superadmin o cualquier usuario")
    parser.add_argument("--email", default="superadmin@sqasa.co", help="Email del usuario (default: superadmin@sqasa.co)")
    parser.add_argument("--secret", default=os.environ.get("JWT_SECRET", "rjA60ixFSb8UfCv5tZMBQ4HmrpYp07izYe5U5d9w83aRLaJLk42QLsfXagc6DwWl"), help="Secreto JWT")
    parser.add_argument("--exp", type=int, default=8, help="Expiración en horas (default: 8)")
    parser.add_argument("--output", help="Archivo de salida para el token (opcional)")
    args = parser.parse_args()

    conn = get_db_connection()
    cursor = conn.cursor()
    user_data = get_superadmin_data(cursor, args.email)
    now = int(time.time())
    payload = {
        **user_data,
        "iat": now,
        "exp": now + 60 * 60 * args.exp
    }
    token = jwt.encode(payload, args.secret, algorithm="HS256")
    print(token)
    if args.output:
        with open(args.output, "w") as f:
            f.write(token if isinstance(token, str) else token.decode())

    # Info de uso
    print("\n--- JWT generado para:", user_data["email"])
    print("Roles:", user_data["roles"])
    print("Permisos:", user_data["permissions"][:5], "... (total:", len(user_data["permissions"]), ")")
    print("tokenVersion:", user_data["tokenVersion"])

if __name__ == "__main__":
    main()
