// Training Jenkinsfile template

pipeline {
    agent any

    triggers {
        githubPush()
    }

    parameters {
        string(name: 'IMAGE_TAG',
               defaultValue: '',
               description: 'PREPROD and PROD only: image tag built by the dev branch, e.g. dev-mshopping-v1.25')
    }

    options {
        buildDiscarder(logRotator(numToKeepStr: '30'))
        timestamps()
    }

    tools {
        maven 'maven_3.9.16'
    }

    environment {
        AWS_ACCOUNT_ID = "445842764710"
        REGION = "ap-south-1"
        REPOSITORY = "mshopping"
        ECR_URL = "${AWS_ACCOUNT_ID}.dkr.ecr.${REGION}.amazonaws.com"
        DEV_IMAGE_TAG = "dev-mshopping-v1.${BUILD_NUMBER}"
    }

    stages {

        stage('Build & Deploy DEV') {
            when { branch 'dev' }
            stages {

                stage('Build') {
                    steps {
                        sh 'mvn clean package'
                    }
                }

                stage('Docker Build') {
                    steps {
                        sh 'docker build -t ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG} .'
                    }
                }

                stage('Push Image') {
                    steps {
                        withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {
                            sh 'docker push ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG}'
                        }
                    }
                }

                stage('Deploy DEV') {
                    steps {
                        script {
                            helmDeploy('dev', env.DEV_IMAGE_TAG)
                        }
                    }
                }
            }
        }

        stage('Deploy PREPROD') {
            when { branch 'preprod' }
            steps {
                script {
                    def devTag = params.IMAGE_TAG?.trim() ?: ''
                    if (!(devTag ==~ /dev-mshopping-v1\.\d+/)) {
                        error("IMAGE_TAG must be a tag built by the dev branch, e.g. dev-mshopping-v1.25 (got '${devTag}')")
                    }

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        // Fail early if this image does not exist in ECR
                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${devTag}"
                    }

                    helmDeploy('preprod', devTag)
                }
            }
        }

        stage('Deploy PROD') {
            when { branch 'prod' }
            steps {
                script {
                    def devTag = params.IMAGE_TAG?.trim() ?: ''
                    if (!(devTag ==~ /dev-mshopping-v1\.\d+/)) {
                        error("IMAGE_TAG must be a tag built by the dev branch, e.g. dev-mshopping-v1.25 (got '${devTag}')")
                    }

                    input message: "Deploy ${devTag} to Production?", ok: 'Deploy'

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        // Fail early if this image does not exist in ECR
                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${devTag}"
                    }

                    helmDeploy('prod', devTag)
                }
            }
        }
    }

    post {
        always {
            sh 'docker image prune -f || true'
        }
    }
}

// Installs or upgrades the Helm release for one environment (dev, preprod or prod).
// --atomic waits for the rollout and rolls back automatically if it fails.
def helmDeploy(String envName, String imageTag) {
    sh """
        helm upgrade --install ${envName}-mshopping helm/mshopping \\
            -f helm/mshopping/values-${envName}.yaml \\
            --set-string image.repository=${env.ECR_URL}/${env.REPOSITORY} \\
            --set-string image.tag=${imageTag} \\
            --namespace ${envName}-mshopping \\
            --create-namespace \\
            --atomic \\
            --timeout 5m
    """
}
