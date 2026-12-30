<?php

function api(): bool
{
    return isset($_SERVER['HTTP_X_API']);
}

function repondre(array $donnees, int $statut = 200): void
{
    http_response_code($statut);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($donnees + ['jeton' => jeton()], JSON_INVALID_UTF8_SUBSTITUTE);
}

/** Échappe un texte avant de l'écrire dans une page. */
function e($texte): string
{
    return htmlspecialchars((string) $texte, ENT_QUOTES, 'UTF-8');
}

function jeton(): string
{
    return $_SESSION['jeton'] ??= bin2hex(random_bytes(32));
}

/** Champ caché à placer dans chaque formulaire. */
function csrf(): string
{
    return '<input type="hidden" name="jeton" value="' . jeton() . '">';
}

/** Cinq essais par minute et par adresse. */
function trop_d_essais(string $action): bool
{
    $fichier = sys_get_temp_dir() . '/essais-' . md5(__DIR__ . $action . ($_SERVER['REMOTE_ADDR'] ?? ''));
    $essais  = is_file($fichier) ? (array) json_decode(file_get_contents($fichier), true) : [];
    $essais  = array_values(array_filter($essais, static fn ($t) => $t > time() - 60));
    if (count($essais) >= 5) {
        return true;
    }
    $essais[] = time();
    file_put_contents($fichier, json_encode($essais), LOCK_EX);

    return false;
}

$config = require __DIR__ . '/config.php';

if ($_SERVER['REQUEST_METHOD'] === 'POST'
    && ! hash_equals(jeton(), (string) ($_SERVER['HTTP_X_CSRF_TOKEN'] ?? (is_string($_POST['jeton'] ?? null) ? $_POST['jeton'] : '')))) {
    http_response_code(403);
    exit('Formulaire expiré. Revenez en arrière et rechargez la page.');
}

if ($config['connexion']
    && ! in_array(parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH), ['/connexion', '/inscription'], true)
    && empty($_SESSION['utilisateur'])) {
    if (api()) {
        repondre(['erreurs' => ['Connectez-vous.']], 401);
    } else {
        header('Location: /connexion');
    }
    exit;
}
