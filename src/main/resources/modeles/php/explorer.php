<?php

// Lancé par FluxFlow, en lecture seule : liste les bases, ou décrit les tables de l'une d'elles.
// Arguments : moteur port utilisateur [base]. Mot de passe dans DEVFLOW_MDP.
// Sortie : une ligne par information, champs séparés par des tabulations.

[, $moteur, $port, $utilisateur] = $argv;
$base = $argv[4] ?? null;
$mode = [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_NUM];
$mdp  = (string) getenv('DEVFLOW_MDP');

function ecrire(...$champs): void
{
    echo implode("\t", array_map(static fn ($c) => str_replace(["\t", "\r", "\n"], ' ', (string) $c), $champs)), "\n";
}

try {
    if ($moteur === 'sqlite') {
        if (! is_file($base)) {
            throw new RuntimeException('Fichier introuvable.');
        }
        $db = new PDO('sqlite:' . $base, null, null, $mode);
    } elseif ($moteur === 'mariadb') {
        $db = new PDO("mysql:host=127.0.0.1;port=$port;charset=utf8mb4", $utilisateur, $mdp, $mode);
    } else {
        $db = new PDO("pgsql:host=127.0.0.1;port=$port;dbname=" . ($base ?? 'postgres'), $utilisateur, $mdp, $mode);
    }
    $lire = static function (string $sql, array $v = []) use ($db): array {
        $q = $db->prepare($sql);
        $q->execute($v);

        return $q->fetchAll();
    };

    if ($base === null) {
        $sql = $moteur === 'mariadb'
            ? "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME NOT IN ('information_schema','mysql','performance_schema','sys','phpmyadmin') ORDER BY 1"
            : "SELECT datname FROM pg_database WHERE NOT datistemplate AND datname <> 'postgres' ORDER BY 1";
        foreach ($lire($sql) as [$nom]) {
            ecrire('D', $nom);
        }
        exit(0);
    }

    // table => [colonnes => [nom => [type, nul, defaut, auto]], cle => [], uniques => [], etrangeres => [col => table]]
    $tables = [];
    $vide   = ['colonnes' => [], 'cle' => [], 'uniques' => [], 'etrangeres' => []];
    if ($moteur === 'sqlite') {
        foreach ($lire("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name") as [$t]) {
            $q        = '"' . str_replace('"', '""', $t) . '"';
            $tables[$t] = $vide;
            foreach ($lire("PRAGMA table_info($q)") as [, $c, $type, $nonNul, $defaut, $pk]) {
                $tables[$t]['colonnes'][$c] = [strtolower($type), ! $nonNul, $defaut, $pk && stripos($type, 'int') !== false];
                if ($pk) {
                    $tables[$t]['cle'][] = $c;
                }
            }
            foreach ($lire("PRAGMA foreign_key_list($q)") as [, , $cible, $de]) {
                $tables[$t]['etrangeres'][$de] = $cible;
            }
            foreach ($lire("PRAGMA index_list($q)") as [, $index, $unique, $origine]) {
                $cols = $lire('PRAGMA index_info("' . str_replace('"', '""', $index) . '")');
                if ($unique && $origine !== 'pk' && count($cols) === 1) {
                    $tables[$t]['uniques'][] = $cols[0][2];
                }
            }
        }
    } elseif ($moteur === 'mariadb') {
        foreach ($lire("SELECT c.TABLE_NAME, c.COLUMN_NAME, c.COLUMN_TYPE, c.IS_NULLABLE, c.COLUMN_DEFAULT, c.EXTRA
                FROM information_schema.COLUMNS c JOIN information_schema.TABLES t USING (TABLE_SCHEMA, TABLE_NAME)
                WHERE c.TABLE_SCHEMA = ? AND t.TABLE_TYPE = 'BASE TABLE' ORDER BY c.TABLE_NAME, c.ORDINAL_POSITION", [$base]) as [$t, $c, $type, $nul, $defaut, $extra]) {
            $tables[$t] ??= $vide;
            $tables[$t]['colonnes'][$c] = [strtolower($type), $nul === 'YES', $defaut === 'NULL' ? null : $defaut, str_contains($extra, 'auto_increment')];
        }
        $parIndex = [];
        foreach ($lire('SELECT TABLE_NAME, INDEX_NAME, COLUMN_NAME FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = ? AND NON_UNIQUE = 0 ORDER BY SEQ_IN_INDEX', [$base]) as [$t, $i, $c]) {
            $parIndex[$t][$i][] = $c;
        }
        foreach ($parIndex as $t => $index) {
            foreach ($index as $nom => $cols) {
                if ($nom === 'PRIMARY') {
                    $tables[$t]['cle'] = $cols;
                } elseif (count($cols) === 1) {
                    $tables[$t]['uniques'][] = $cols[0];
                }
            }
        }
        foreach ($lire('SELECT TABLE_NAME, COLUMN_NAME, REFERENCED_TABLE_NAME FROM information_schema.KEY_COLUMN_USAGE
                WHERE TABLE_SCHEMA = ? AND REFERENCED_TABLE_NAME IS NOT NULL', [$base]) as [$t, $c, $cible]) {
            $tables[$t]['etrangeres'][$c] = $cible;
        }
    } else {
        foreach ($lire("SELECT c.table_name, c.column_name, c.data_type, c.is_nullable, c.column_default, c.is_identity,
                    c.character_maximum_length, c.numeric_precision, c.numeric_scale
                FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name)
                WHERE c.table_schema = 'public' AND t.table_type = 'BASE TABLE' ORDER BY c.table_name, c.ordinal_position") as [$t, $c, $type, $nul, $defaut, $identite, $long, $p, $e]) {
            $tables[$t] ??= $vide;
            if ($type === 'character varying' || $type === 'character') {
                $type = "varchar($long)";
            } elseif ($type === 'numeric' && $p !== null) {
                $type = "decimal($p,$e)";
            }
            $auto = $identite === 'YES' || str_starts_with((string) $defaut, 'nextval(');
            $tables[$t]['colonnes'][$c] = [$type, $nul === 'YES', $defaut, $auto];
        }
        foreach ($lire("SELECT r.relname, i.indisprimary, string_agg(a.attname, ',') FROM pg_index i
                JOIN pg_class r ON r.oid = i.indrelid JOIN pg_namespace n ON n.oid = r.relnamespace
                JOIN pg_attribute a ON a.attrelid = r.oid AND a.attnum = ANY(i.indkey)
                WHERE n.nspname = 'public' AND i.indisunique GROUP BY r.relname, i.indexrelid, i.indisprimary") as [$t, $primaire, $cols]) {
            $cols = explode(',', $cols);
            if ($primaire) {
                $tables[$t]['cle'] = $cols;
            } elseif (count($cols) === 1) {
                $tables[$t]['uniques'][] = $cols[0];
            }
        }
        foreach ($lire("SELECT r.relname, a.attname, f.relname FROM pg_constraint c
                JOIN pg_class r ON r.oid = c.conrelid JOIN pg_class f ON f.oid = c.confrelid
                JOIN pg_namespace n ON n.oid = r.relnamespace
                JOIN pg_attribute a ON a.attrelid = r.oid AND a.attnum = c.conkey[1]
                WHERE c.contype = 'f' AND n.nspname = 'public'") as [$t, $c, $cible]) {
            $tables[$t]['etrangeres'][$c] = $cible;
        }
    }
    unset($tables['devflow_utilisateur']);

    $nomValide = static fn (string $n) => (bool) preg_match('/^[a-z][a-z0-9_]{0,29}$/', $n);
    $reserves  = ['base', 'connexion', 'crud', 'deconnexion', 'errors', 'inscription'];
    $gardees   = [];
    $liaisons  = [];
    foreach ($tables as $t => $d) {
        $cols = array_keys($d['colonnes']);
        if (count($cols) === 2 && count($d['etrangeres']) === 2 && count($d['cle']) === 2) {
            $liaisons[$t] = $d;
            continue;
        }
        if (! $nomValide($t) || in_array($t, $reserves, true)) {
            ecrire('W', "Table « $t » ignorée : nom non pris en charge.");
        } elseif ($d['cle'] !== ['id'] || ! $d['colonnes']['id'][3]) {
            ecrire('W', "Table « $t » ignorée : il faut une clé primaire « id » automatique.");
        } else {
            $gardees[$t] = $d;
        }
    }

    foreach ($gardees as $t => $d) {
        $lignes = [];
        foreach ($d['colonnes'] as $c => [$type, $nul, $defaut]) {
            if ($c === 'id') {
                continue;
            }
            if (! $nomValide($c)) {
                ecrire('W', "Colonne « $t.$c » ignorée : nom non pris en charge.");
                continue;
            }
            if (preg_match('/pass|mdp|mot_de_passe/', $c)) {
                ecrire('W', "Colonne « $t.$c » ignorée : un mot de passe n'est pas affiché sur le site.");
                continue;
            }
            if (preg_match('/blob|binary|bytea/', $type) || (! $nul && $defaut !== null && preg_match('/current_timestamp|now\(\)/i', $defaut))) {
                continue;
            }
            $obligatoire = ! $nul;
            $cible       = $d['etrangeres'][$c] ?? null;
            if ($cible !== null && isset($gardees[$cible])) {
                $lignes[] = ['F', $t, $c, $cible, (int) ($obligatoire && $cible !== $t)];
                continue;
            }
            $taille = '';
            if (preg_match('/^(tinyint\(1\)|bool)/', $type)) {
                $genre = 'BOOLEEN';
            } elseif (str_contains($type, 'int')) {
                $genre = 'ENTIER';
            } elseif (preg_match('/^(decimal|numeric)(\((\d+),\s*(\d+)\))?/', $type, $m)) {
                $genre  = 'DECIMAL';
                $taille = isset($m[3]) ? "{$m[3]},{$m[4]}" : '';
            } elseif (preg_match('/float|double|real/', $type)) {
                $genre  = 'DECIMAL';
                $taille = '20,6';
            } elseif (preg_match('/datetime|timestamp/', $type)) {
                $genre = 'DATE_HEURE';
            } elseif ($type === 'date') {
                $genre = 'DATE';
            } elseif (preg_match('/char\((\d+)\)/', $type, $m) && $m[1] <= 16000) {
                $genre  = 'TEXTE';
                $taille = $m[1];
            } elseif (str_contains($type, 'text')) {
                $genre = 'TEXTE_LONG';
            } else {
                $genre = 'TEXTE';
            }
            $unique   = $genre !== 'TEXTE_LONG' && in_array($c, $d['uniques'], true);
            $lignes[] = ['C', $t, $c, $genre, $taille, (int) ($obligatoire && $genre !== 'BOOLEEN'), (int) $unique];
        }
        ecrire('T', $t);
        foreach ($lignes as $l) {
            ecrire(...$l);
        }
    }

    $vues = [];
    foreach ($liaisons as $t => $d) {
        [$colA, $colB] = array_keys($d['etrangeres']);
        [$a, $b]       = array_values($d['etrangeres']);
        $paire         = $a < $b ? "$a $b" : "$b $a";
        if ($nomValide($t) && $a !== $b && isset($gardees[$a], $gardees[$b]) && ! isset($vues[$paire])
            && $nomValide($colA) && $nomValide($colB)) {
            $vues[$paire] = true;
            ecrire('L', $t, $a, $colA, $b, $colB);
        } else {
            ecrire('W', "Table de liaison « $t » ignorée.");
        }
    }
} catch (Throwable $e) {
    echo $e->getMessage(), "\n";
    exit(1);
}
