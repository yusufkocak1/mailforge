// MailForge operations from the Jenkins UI, so the server terminal is not needed.
// Separate job from the deploy pipeline: Script Path = ci/ops.Jenkinsfile.
// Runs docker commands against the host's Docker (the same socket the deploy job uses).
pipeline {
    agent any

    parameters {
        choice(name: 'ACTION', choices: [
            'STATUS',
            'LOGS',
            'RESTART',
            'MAIL_QUEUE',
            'FLUSH_QUEUE',
            'BACKUP_DB',
            'GENERATE_SECRETS',
            'IMAPSYNC',
            'STOP_OLD_SERVER',
            'START_OLD_SERVER'
        ], description: '''STATUS: konteyner durumları ve kuyruk özeti
LOGS: seçilen servisin son satırları
RESTART: seçilen servisi yeniden başlat
MAIL_QUEUE: Postfix kuyruğunu listele
FLUSH_QUEUE: kuyruktakileri hemen yeniden dene
BACKUP_DB: veritabanı yedeği al (mailforge-backups volume, son 14 tutulur)
GENERATE_SECRETS: .env için rastgele sırlar üret (sonra bu build'i sil)
IMAPSYNC: eski sunucudaki bir kutuyu MailForge'a kopyala
STOP_OLD_SERVER: Poste.io'yu durdur ve açılışta başlamasını kapat (CONFIRM gerekir)
START_OLD_SERVER: geri dönüş, MailForge posta servislerini durdurup Poste.io'yu aç (CONFIRM gerekir)''')
        choice(name: 'SERVICE', choices: [
            'mailforge-postfix', 'mailforge-gateway', 'mailforge-backend', 'mailforge-dovecot',
            'mailforge-rspamd', 'mailforge-frontend', 'mailforge-postgres', 'mailforge-redis', 'mailforge-certbot'
        ], description: 'LOGS ve RESTART için')
        string(name: 'LINES', defaultValue: '200', description: 'LOGS: kaç satır')
        string(name: 'OLD_CONTAINER', defaultValue: 'poste', description: 'Poste.io konteynerinin adı (Portainer → Containers listesindeki ad)')
        string(name: 'MAILBOX', defaultValue: '', description: 'IMAPSYNC: kopyalanacak adres (iki tarafta aynı, ör. info@ornek.com)')
        password(name: 'OLD_PASSWORD', defaultValue: '', description: 'IMAPSYNC: kutunun Poste.io şifresi')
        password(name: 'NEW_PASSWORD', defaultValue: '', description: 'IMAPSYNC: kutunun MailForge şifresi')
        string(name: 'OLD_HOST', defaultValue: 'host.docker.internal', description: 'IMAPSYNC: eski IMAP sunucusu (aynı makinedeyse değiştirme)')
        string(name: 'OLD_PORT', defaultValue: '993', description: 'IMAPSYNC: eski IMAP portu (SSL)')
        booleanParam(name: 'CONFIRM', defaultValue: false, description: 'STOP_OLD_SERVER ve START_OLD_SERVER için işaretle')
    }

    options {
        disableConcurrentBuilds()
        timeout(time: 3, unit: 'HOURS')
        buildDiscarder(logRotator(numToKeepStr: '50'))
    }

    // Nightly database backup: a timer-started build runs BACKUP_DB whatever ACTION says.
    triggers {
        cron('H 3 * * *')
    }

    stages {
        stage('Describe') {
            steps {
                script {
                    boolean timer = !currentBuild.getBuildCauses('hudson.triggers.TimerTrigger$TimerTriggerCause').isEmpty()
                    env.OPS_ACTION = timer ? 'BACKUP_DB' : (params.ACTION ?: 'STATUS')
                    currentBuild.displayName = "#${env.BUILD_NUMBER} — ${env.OPS_ACTION}"
                    if (env.OPS_ACTION in ['LOGS', 'RESTART']) {
                        currentBuild.displayName += " ${params.SERVICE}"
                    }
                    if (env.OPS_ACTION == 'IMAPSYNC') {
                        currentBuild.displayName += " ${params.MAILBOX}"
                    }
                }
            }
        }

        stage('STATUS') {
            when { expression { env.OPS_ACTION == 'STATUS' } }
            steps {
                sh '''
                  docker ps -a --filter name=mailforge- --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
                  echo
                  echo "Postfix kuyruğu:"
                  docker exec mailforge-postfix postqueue -p | tail -n 1
                  echo
                  echo "Docker disk kullanımı:"
                  docker system df
                '''
            }
        }

        stage('LOGS') {
            when { expression { env.OPS_ACTION == 'LOGS' } }
            steps {
                sh 'docker logs --tail "$LINES" --timestamps "$SERVICE" 2>&1'
            }
        }

        stage('RESTART') {
            when { expression { env.OPS_ACTION == 'RESTART' } }
            steps {
                sh 'docker restart "$SERVICE" && sleep 5 && docker ps --filter "name=$SERVICE" --format "{{.Names}}: {{.Status}}"'
            }
        }

        stage('MAIL_QUEUE') {
            when { expression { env.OPS_ACTION == 'MAIL_QUEUE' } }
            steps {
                sh 'docker exec mailforge-postfix postqueue -p'
            }
        }

        stage('FLUSH_QUEUE') {
            when { expression { env.OPS_ACTION == 'FLUSH_QUEUE' } }
            steps {
                sh 'docker exec mailforge-postfix postqueue -f && echo "Kuyruktaki mesajlar yeniden denenmeye başladı."'
            }
        }

        stage('BACKUP_DB') {
            when { expression { env.OPS_ACTION == 'BACKUP_DB' } }
            steps {
                sh '''
                  set -e
                  NAME="mailforge-$(date +%Y%m%d-%H%M).dump"
                  docker exec mailforge-postgres sh -c "umask 077 && pg_dump -U mailforge -Fc mailforge > /backups/$NAME"
                  docker exec mailforge-postgres sh -c 'ls -1t /backups/*.dump | tail -n +15 | xargs -r rm -f'
                  echo "Yedek alındı: $NAME"
                  docker exec mailforge-postgres sh -c 'ls -lh /backups'
                '''
            }
        }

        stage('GENERATE_SECRETS') {
            when { expression { env.OPS_ACTION == 'GENERATE_SECRETS' } }
            steps {
                sh '''
                  set +x
                  rand() { head -c "$1" /dev/urandom | base64 | tr -d '/+=\\n' | cut -c1-"$2"; }
                  hex() { head -c "$1" /dev/urandom | od -An -tx1 | tr -d ' \\n'; }
                  echo "----- .env dosyasına kopyala -----"
                  echo "DB_PASSWORD=$(rand 32 32)"
                  echo "DB_READER_PASSWORD=$(rand 32 32)"
                  echo "JWT_SECRET=$(rand 64 64)"
                  echo "SECRET_ENC_KEY=$(hex 16)"
                  echo "SERVICE_TOKEN=$(hex 24)"
                  echo "SUPERADMIN_PASSWORD=$(rand 24 20)"
                  echo "----------------------------------"
                  echo "Kopyaladıktan sonra bu build'i silin (build sayfası → Delete build)."
                '''
            }
        }

        stage('IMAPSYNC') {
            when { expression { env.OPS_ACTION == 'IMAPSYNC' } }
            steps {
                script {
                    if (!params.MAILBOX?.trim()) {
                        error('MAILBOX boş olamaz')
                    }
                }
                // Passwords reach imapsync through environment variables, never the command line.
                sh '''
                  set +x -e
                  export IMAPSYNC_PASSWORD1="$OLD_PASSWORD" IMAPSYNC_PASSWORD2="$NEW_PASSWORD"
                  docker run --rm \
                    --network mailforge_internal \
                    --add-host host.docker.internal:host-gateway \
                    -e IMAPSYNC_PASSWORD1 \
                    -e IMAPSYNC_PASSWORD2 \
                    gilleslamiral/imapsync imapsync \
                      --host1 "$OLD_HOST" --port1 "$OLD_PORT" --ssl1 --user1 "$MAILBOX" \
                      --host2 mailforge-dovecot --port2 993 --ssl2 --user2 "$MAILBOX" \
                      --automap --nolog
                '''
            }
        }

        stage('STOP_OLD_SERVER') {
            when { expression { env.OPS_ACTION == 'STOP_OLD_SERVER' } }
            steps {
                script {
                    if (!params.CONFIRM) {
                        error('CONFIRM işaretlenmedi, hiçbir şey yapılmadı')
                    }
                }
                sh '''
                  set -e
                  docker update --restart=no "$OLD_CONTAINER"
                  docker stop "$OLD_CONTAINER"
                  echo "$OLD_CONTAINER durduruldu ve açılışta başlamayacak. Verisi silinmedi."
                  echo "Şimdi mailforge deploy job'unu DEPLOY_ENGINE işaretli çalıştırın."
                '''
            }
        }

        stage('START_OLD_SERVER') {
            when { expression { env.OPS_ACTION == 'START_OLD_SERVER' } }
            steps {
                script {
                    if (!params.CONFIRM) {
                        error('CONFIRM işaretlenmedi, hiçbir şey yapılmadı')
                    }
                }
                sh '''
                  set -e
                  docker stop mailforge-postfix mailforge-dovecot 2>/dev/null || true
                  docker update --restart=unless-stopped "$OLD_CONTAINER"
                  docker start "$OLD_CONTAINER"
                  echo "Geri dönüldü: $OLD_CONTAINER çalışıyor, MailForge posta servisleri durduruldu."
                  echo "Panel ve API çalışmaya devam ediyor. MailForge'a dönmek için deploy job'unu DEPLOY_ENGINE işaretli çalıştırın."
                '''
            }
        }
    }
}
