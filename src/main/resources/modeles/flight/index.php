<?php

require __DIR__ . '/../vendor/autoload.php';

session_set_cookie_params(['httponly' => true, 'samesite' => 'Lax']);
session_start();

// Le serveur PHP intégré passe l'adresse demandée dans SCRIPT_NAME : on fixe la racine.
Flight::set('flight.base_url', '/');
Flight::set('flight.views.path', dirname(__DIR__) . '/app/views');

require dirname(__DIR__) . '/app/securite.php';
require dirname(__DIR__) . '/app/routes.php';

Flight::start();
