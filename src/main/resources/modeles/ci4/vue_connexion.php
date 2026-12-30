<?= $this->setData(['titre' => 'Connexion'])->extend('layout') ?>
<?= $this->section('contenu') ?>
<?php if ($erreur): ?><p class="erreur"><?= esc($erreur) ?></p><?php endif ?>
<form method="post" action="<?= site_url('connexion') ?>">
    <?= csrf_field() ?>
    <label for="identifiant">Identifiant</label>
    <input id="identifiant" name="identifiant" required autofocus>
    <label for="mot_de_passe">Mot de passe</label>
    <input type="password" id="mot_de_passe" name="mot_de_passe" required>
    <p><button>Se connecter</button></p>
</form>
<?php if (config('Acces')->inscription): ?>
    <p><a href="<?= site_url('inscription') ?>">Créer un compte</a></p>
<?php endif ?>
<?= $this->endSection() ?>
