<?php

// php database/installer.php : crée la base et ses tables. Une base existante n'est pas modifiée,
// sauf l'ajout de la table des comptes. Mot de passe de la base : variable DEVFLOW_MDP.

$racine = dirname(__DIR__);
$c      = json_decode(file_get_contents($racine . '/devflow.json'), true);
$mdp    = (string) getenv('DEVFLOW_MDP');
$mode   = [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION];
$sql    = array_filter(array_map('trim', explode(";\n", str_replace("\r", '', file_get_contents(__DIR__ . '/schema.sql')))));

try {
    $nouvelle = false;
    $absente  = static function (): void {
        throw new RuntimeException('La base choisie est introuvable : elle doit déjà exister.');
    };
    if ($c['moteur'] === 'sqlite') {
        $fichier = $racine . '/' . $c['fichierSqlite'];
        if (! is_dir(dirname($fichier))) {
            mkdir(dirname($fichier), 0777, true);
        }
        $nouvelle = ! is_file($fichier) || filesize($fichier) === 0;
        if ($c['existante'] && $nouvelle) {
            $absente();
        }
        $ouvrir   = static fn () => new PDO('sqlite:' . $fichier, null, null, $mode);
        $effacer  = static fn () => unlink($fichier);
    } elseif ($c['moteur'] === 'mariadb') {
        $dsn     = "mysql:host=127.0.0.1;port={$c['portBase']};charset=utf8mb4";
        $serveur = new PDO($dsn, $c['utilisateur'], $mdp, $mode);
        $q       = $serveur->prepare('SELECT 1 FROM information_schema.SCHEMATA WHERE SCHEMA_NAME = ?');
        $q->execute([$c['base']]);
        if (! $q->fetchColumn()) {
            $c['existante'] && $absente();
            $serveur->exec("CREATE DATABASE `{$c['base']}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            $nouvelle = true;
        }
        $ouvrir  = static fn () => new PDO("$dsn;dbname={$c['base']}", $c['utilisateur'], $mdp, $mode);
        $effacer = static fn () => $serveur->exec("DROP DATABASE `{$c['base']}`");
    } else {
        $dsn     = "pgsql:host=127.0.0.1;port={$c['portBase']};dbname=";
        $serveur = new PDO($dsn . 'postgres', $c['utilisateur'], $mdp, $mode);
        $q       = $serveur->prepare('SELECT 1 FROM pg_database WHERE datname = ?');
        $q->execute([$c['base']]);
        if (! $q->fetchColumn()) {
            $c['existante'] && $absente();
            $serveur->exec("CREATE DATABASE \"{$c['base']}\" ENCODING 'UTF8' TEMPLATE template0");
            $nouvelle = true;
        }
        $ouvrir  = static fn () => new PDO($dsn . $c['base'], $c['utilisateur'], $mdp, $mode);
        $effacer = static fn () => $serveur->exec("DROP DATABASE \"{$c['base']}\"");
    }

    $db = $ouvrir();
    if ($nouvelle) {
        try {
            foreach ($sql as $instruction) {
                $db->exec($instruction);
            }
        } catch (Throwable $e) {
            $db = null;
            $effacer();
            throw $e;
        }
        echo "Base et tables créées.\n";
    } else {
        echo "La base existe déjà : ses tables ne sont pas modifiées.\n";
    }

    if ($c['connexion']) {
        $id = ['mariadb' => 'INT AUTO_INCREMENT PRIMARY KEY', 'pgsql' => 'SERIAL PRIMARY KEY',
            'sqlite' => 'INTEGER PRIMARY KEY AUTOINCREMENT'][$c['moteur']];
        $db->exec("CREATE TABLE IF NOT EXISTS devflow_utilisateur (id $id,"
            . ' identifiant VARCHAR(50) NOT NULL UNIQUE, mot_de_passe VARCHAR(255) NOT NULL)');
        $compte = (string) getenv('DEVFLOW_COMPTE');
        if ($compte !== '') {
            $q = $db->prepare('SELECT 1 FROM devflow_utilisateur WHERE identifiant = ?');
            $q->execute([$compte]);
            if ($q->fetchColumn()) {
                echo "Le compte « $compte » existe déjà : son mot de passe est conservé.\n";
            } else {
                $db->prepare('INSERT INTO devflow_utilisateur (identifiant, mot_de_passe) VALUES (?, ?)')
                    ->execute([$compte, password_hash((string) getenv('DEVFLOW_COMPTE_MDP'), PASSWORD_DEFAULT)]);
                echo "Compte « $compte » créé.\n";
            }
        }
    }
} catch (Throwable $e) {
    echo $e->getMessage(), "\n";
    exit(1);
}
