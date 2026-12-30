<!doctype html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><?= e($titre) ?></title>
    <style>
        body { font-family: system-ui, sans-serif; margin: 0; color: #1f2937; background: #f9fafb; }
        nav { background: #1f2937; padding: 12px 24px; display: flex; gap: 20px; flex-wrap: wrap; }
        nav a { color: #fff; text-decoration: none; }
        main { max-width: 960px; margin: 24px auto; padding: 0 16px; overflow-x: auto; }
        table { width: 100%; border-collapse: collapse; background: #fff; }
        th, td { border: 1px solid #e5e7eb; padding: 8px 10px; text-align: left; }
        label { display: block; margin: 12px 0 4px; font-weight: 600; }
        input:not([type=checkbox]), select, textarea { width: 100%; box-sizing: border-box; padding: 8px; }
        fieldset label { font-weight: 400; margin: 4px 0; }
        button, .bouton { padding: 7px 14px; cursor: pointer; }
        .ok { color: #15803d; }
        .erreur { color: #b91c1c; }
        form.ligne { display: inline; }
    </style>
</head>
<body>
<nav>
    <a href="/">Accueil</a>
    <?php foreach (require dirname(__DIR__) . '/menu.php' as $table): ?>
        <a href="/<?= e($table) ?>"><?= e($table) ?></a>
    <?php endforeach ?>
    <?php if (! empty($_SESSION['utilisateur'])): ?>
        <form class="ligne" method="post" action="/deconnexion" style="margin-left:auto">
            <?= csrf() ?>
            <button>Déconnexion (<?= e($_SESSION['utilisateur']) ?>)</button>
        </form>
    <?php endif ?>
</nav>
<main>
    <h1><?= e($titre) ?></h1>
    <?php if (! empty($_SESSION['message'])): ?><p class="ok"><?= e($_SESSION['message']) ?></p><?php unset($_SESSION['message']); endif ?>
    <?php if (! empty($_SESSION['erreur'])): ?><p class="erreur"><?= e($_SESSION['erreur']) ?></p><?php unset($_SESSION['erreur']); endif ?>
    <?= $contenu ?>
</main>
</body>
</html>
