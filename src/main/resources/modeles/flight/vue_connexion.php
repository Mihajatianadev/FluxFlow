<?php if ($erreur): ?><p class="erreur"><?= e($erreur) ?></p><?php endif ?>
<form method="post" action="/connexion">
    <?= csrf() ?>
    <label for="identifiant">Identifiant</label>
    <input id="identifiant" name="identifiant" required autofocus>
    <label for="mot_de_passe">Mot de passe</label>
    <input type="password" id="mot_de_passe" name="mot_de_passe" required>
    <p><button>Se connecter</button></p>
</form>
<?php if ($inscription): ?>
    <p><a href="/inscription">Créer un compte</a></p>
<?php endif ?>
