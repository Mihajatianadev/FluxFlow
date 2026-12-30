<?php

namespace App;

use PDO;

class Db
{
    private static ?PDO $pdo = null;

    public static function pdo(): PDO
    {
        if (self::$pdo !== null) {
            return self::$pdo;
        }
        $c    = require __DIR__ . '/config.php';
        $mode = [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC];
        if ($c['moteur'] === 'sqlite') {
            self::$pdo = new PDO('sqlite:' . dirname(__DIR__) . '/' . $c['base'], null, null, $mode);
            self::$pdo->exec('PRAGMA foreign_keys = ON');
        } else {
            $local = require __DIR__ . '/config.local.php';
            $dsn   = ($c['moteur'] === 'mariadb' ? 'mysql' : 'pgsql') . ":host=127.0.0.1;port={$c['port']};dbname={$c['base']}";
            if ($c['moteur'] === 'mariadb') {
                $dsn .= ';charset=utf8mb4';
            }
            self::$pdo = new PDO($dsn, $c['utilisateur'], $local['motdepasse'], $mode);
        }

        return self::$pdo;
    }

    /** Entoure un nom de table ou de colonne (les noms viennent du code, jamais du visiteur). */
    public static function nom(string $nom): string
    {
        return self::pdo()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql' ? "`$nom`" : "\"$nom\"";
    }

    public static function executer(string $sql, array $valeurs = []): \PDOStatement
    {
        $q = self::pdo()->prepare($sql);
        $q->execute($valeurs);

        return $q;
    }
}
